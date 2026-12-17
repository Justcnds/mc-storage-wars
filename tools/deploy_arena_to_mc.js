#!/usr/bin/env node
'use strict';

const fs = require('fs');
const vm = require('vm');
const path = require('path');

const BRIDGE_URL = 'http://127.0.0.1:18080/api/action';
const BUILD_FILE = path.join(__dirname, 'build-arena.js');
const ORIGIN = { x: 320, y: -61, z: -335 }; // Clean superflat patch verified East of existing street
const G = 64;
const DY = ORIGIN.y - G; // 64 -> -61 (walkable y=65 -> -60)

const WAREHOUSES = [
  { idx: 1, x0: -24, x1: -14, side: 'north', owner: '屠夫' },
  { idx: 2, x0: -12, x1: -2,  side: 'north', owner: '冒险家' },
  { idx: 3, x0: 2,   x1: 12,  side: 'north', owner: '宠物店老板' },
  { idx: 4, x0: 14,  x1: 24,  side: 'north', owner: '魔术师' },
  { idx: 5, x0: -24, x1: -14, side: 'south', owner: '钓鱼佬' },
  { idx: 6, x0: -12, x1: -2,  side: 'south', owner: '炼金师' },
  { idx: 7, x0: 2,   x1: 12,  side: 'south', owner: '铁匠' },
  { idx: 8, x0: 14,  x1: 24,  side: 'south', owner: '收藏家' }
];

function norm(a, b) {
  return a < b ? [a | 0, b | 0] : [b | 0, a | 0];
}

function runVirtualBuild() {
  const blocks = new Map();
  const key = (x, y, z) => x + ',' + y + ',' + z;
  const setVox = (x, y, z, b) => {
    const k = key(x, y, z);
    if (!b || b === 'air' || b === 'minecraft:air') {
      blocks.delete(k);
    } else {
      blocks.set(k, b);
    }
  };

  const sandbox = {
    G,
    Math,
    console: { log() {}, warn() {}, error() {} },
    fill(x0, y0, z0, x1, y1, z1, b) {
      [x0, x1] = norm(x0, x1);
      [y0, y1] = norm(y0, y1);
      [z0, z1] = norm(z0, z1);
      for (let y = y0; y <= y1; y++) {
        for (let z = z0; z <= z1; z++) {
          for (let x = x0; x <= x1; x++) {
            setVox(x, y, z, b);
          }
        }
      }
    },
    set(x, y, z, b) {
      setVox(x | 0, y | 0, z | 0, b);
    },
    clear(x0, y0, z0, x1, y1, z1) {
      [x0, x1] = norm(x0, x1);
      [y0, y1] = norm(y0, y1);
      [z0, z1] = norm(z0, z1);
      for (let y = y0; y <= y1; y++) {
        for (let z = z0; z <= z1; z++) {
          for (let x = x0; x <= x1; x++) {
            blocks.delete(key(x, y, z));
          }
        }
      }
    },
    mirrorBlock() {},
    rotateBlock() {},
    title() {},
    note() {},
    inspectPath() {},
    inspectBuilding() {},
  };
  sandbox.globalThis = sandbox;
  vm.createContext(sandbox);
  vm.runInContext(fs.readFileSync(BUILD_FILE, 'utf8'), sandbox, { timeout: 60000 });

  // Swap the 8 central warehouse shutter panels to yuushya:a_metal_blindwall_1
  for (const w of WAREHOUSES) {
    const isN = w.side === 'north';
    const zDoor = isN ? -6 : 6;
    const facing = isN ? 'south' : 'north';
    const shutter = `yuushya:a_metal_blindwall_1[facing=${facing}]`;
    for (let y = G + 1; y <= G + 4; y++) {
      for (let x = w.x0 + 1; x <= w.x1 - 1; x++) {
        setVox(x, y, zDoor, shutter);
      }
    }
  }

  const out = [];
  for (const [k, blk] of blocks.entries()) {
    const [lx, ly, lz] = k.split(',').map(Number);
    out.push({
      x: lx + ORIGIN.x,
      y: ly + DY,
      z: lz + ORIGIN.z,
      block: blk.includes(':') ? blk : 'minecraft:' + blk
    });
  }
  return out;
}

async function callBridge(token, action, params) {
  const res = await fetch(BRIDGE_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + token
    },
    body: JSON.stringify({ action, params })
  });
  const json = await res.json();
  if (!json.ok) {
    throw new Error(`Bridge error (${action}): ${json.error || JSON.stringify(json)}`);
  }
  return json.data;
}

async function main() {
  const statusRes = await fetch('http://127.0.0.1:18080/api/status').then(r => r.json());
  if (!statusRes.ok || !statusRes.data.inWorld) {
    throw new Error('Minecraft world is not active.');
  }
  const token = statusRes.data.remoteHttpToken;
  console.log(`Connected to world "${statusRes.data.worldName}" as ${statusRes.data.playerName}`);

  const blocks = runVirtualBuild();
  console.log(`Prepared ${blocks.length} final blocks centered at (${ORIGIN.x}, ${ORIGIN.y}, ${ORIGIN.z})`);

  // Clear old arena volume cleanly above ground (-60..-30) before placing v2 blocks
  await callBridge(token, 'fill_blocks', {
    x1: ORIGIN.x - 71, y1: ORIGIN.y + 1, z1: ORIGIN.z - 71,
    x2: ORIGIN.x + 71, y2: ORIGIN.y + 30, z2: ORIGIN.z,
    block: 'minecraft:air', mode: 'replace', flags: 2
  });
  await callBridge(token, 'fill_blocks', {
    x1: ORIGIN.x - 71, y1: ORIGIN.y + 1, z1: ORIGIN.z + 1,
    x2: ORIGIN.x + 71, y2: ORIGIN.y + 30, z2: ORIGIN.z + 71,
    block: 'minecraft:air', mode: 'replace', flags: 2
  });
  console.log('Cleared old arena air volume.');

  // Upload in batches of 4000 blocks
  const BATCH = 4000;
  for (let i = 0; i < blocks.length; i += BATCH) {
    const chunk = blocks.slice(i, i + BATCH);
    await callBridge(token, 'set_blocks', { blocks: chunk, flags: 2 });
    console.log(`Placed ${Math.min(i + BATCH, blocks.length)} / ${blocks.length} blocks`);
  }

  // Remove old text_display entities in center promenade if re-running, then summon the 8 warehouse owner signs
  await callBridge(token, 'command', {
    command: `kill @e[type=minecraft:text_display,x=${ORIGIN.x},y=${ORIGIN.y + 4},z=${ORIGIN.z},distance=..35]`
  });

  for (const w of WAREHOUSES) {
    const isN = w.side === 'north';
    const mx = Math.floor((w.x0 + w.x1) / 2) + 0.5 + ORIGIN.x;
    const my = ORIGIN.y + 4.25; // Cleanly framed right beneath the front awning lip (-56.75)
    const mz = (isN ? -4.5 : 5.5) + ORIGIN.z; // North: -339.5, South: -329.5
    const yaw = isN ? '0f' : '180f'; // North row faces South (+Z), South row faces North (-Z)
    const nbtText = JSON.stringify({ text: `#${w.idx} 前主人: ${w.owner}`, color: 'gold', bold: true });
    await callBridge(token, 'command', {
      command: `summon minecraft:text_display ${mx} ${my} ${mz} {billboard:"fixed",Rotation:[${yaw},0f],line_width:320,background:1610612736,transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[2.4f,2.4f,2.4f]},text:'${nbtText}'}`
    });
  }
  console.log('Spawned 8 warehouse owner text_display signs.');

  // Teleport player to scenic overlook above the new circular Battle Royale district
  await callBridge(token, 'tp', {
    x: ORIGIN.x + 0.5,
    y: ORIGIN.y + 28,
    z: ORIGIN.z - 56,
    yaw: 0,
    pitch: 24
  });
  console.log('Teleported player to overview position.');
}

main().catch(err => {
  console.error(err);
  process.exit(1);
});
