// ============================================================================
// lib/core.js —— 结构内核（贴件 / 保留盒 / 带勒脚檐口的墙 / 楼梯井 / 房间）
// 贴在本文件前面的必须先有：fill / set / clear / G（沙箱给的）
// 设计要点：
//   1. 墙只在一个地方生成（wallX / wallZ / ringWall），门窗是在墙上"挖+补"，不是另画
//   2. 楼梯井先登记"保留盒"，之后任何 solid() 都写不进去 —— 从机制上保证不被墙堵
//   3. 家具走 stamp()，预制件全部按"朝北"写，旋转由框架负责
// ============================================================================

var DIRK = { n: 0, e: 1, s: 2, w: 3 };
var DIRV = { n: [0, -1], s: [0, 1], e: [1, 0], w: [-1, 0] };
var DIRF = { n: 'north', s: 'south', e: 'east', w: 'west' };

// ---------- 旋转 ----------
function rotOffset(lx, lz, k, w, d) {
  switch (k & 3) {
    case 0: return [lx, lz];
    case 1: return [d - 1 - lz, lx];
    case 2: return [w - 1 - lx, d - 1 - lz];
    default: return [lz, w - 1 - lx];
  }
}
var FACE_CW = { north: 'east', east: 'south', south: 'west', west: 'north' };
function rotState(block, k) {
  if (!k || typeof block !== 'string') return block;
  var b = block;
  for (var i = 0; i < (k & 3); i++) {
    b = b.replace(/facing=(north|east|south|west)/, function (_, f) { return 'facing=' + FACE_CW[f]; });
    b = b.replace(/axis=([xz])/, function (_, a) { return 'axis=' + (a === 'x' ? 'z' : 'x'); });
  }
  return b;
}

// ---------- 保留盒（楼梯井 / 天井 / 挑空） ----------
var RSV = [], ROOMS = [], OPENS = [], CLEAR = [];
// CLEAR：必须保持空气的盒子（楼梯头顶净空）。检查器只认这个，不去管楼梯下面的实心填充。
function mustBeAir(x0, y0, z0, x1, y1, z1) {
  CLEAR.push({
    x0: Math.min(x0, x1), x1: Math.max(x0, x1),
    y0: Math.min(y0, y1), y1: Math.max(y0, y1),
    z0: Math.min(z0, z1), z1: Math.max(z0, z1)
  });
}
function reserve(name, x0, y0, z0, x1, y1, z1) {
  RSV.push({
    n: name,
    x0: Math.min(x0, x1), x1: Math.max(x0, x1),
    y0: Math.min(y0, y1), y1: Math.max(y0, y1),
    z0: Math.min(z0, z1), z1: Math.max(z0, z1)
  });
}
function rsHit(b, x0, y0, z0, x1, y1, z1) {
  return x0 <= b.x1 && b.x0 <= x1 && y0 <= b.y1 && b.y0 <= y1 && z0 <= b.z1 && b.z0 <= z1;
}
// 所有结构填充都必须走 solid()：它会自动避开保留盒
function solid(x0, y0, z0, x1, y1, z1, blk) {
  if (x0 > x1) { var t = x0; x0 = x1; x1 = t; }
  if (y0 > y1) { var t2 = y0; y0 = y1; y1 = t2; }
  if (z0 > z1) { var t3 = z0; z0 = z1; z1 = t3; }
  var any = false;
  for (var i = 0; i < RSV.length; i++) { if (rsHit(RSV[i], x0, y0, z0, x1, y1, z1)) { any = true; break; } }
  if (!any) { fill(x0, y0, z0, x1, y1, z1, blk); return; }
  for (var y = y0; y <= y1; y++) for (var z = z0; z <= z1; z++) for (var x = x0; x <= x1; x++) {
    var ok = true;
    for (var j = 0; j < RSV.length; j++) {
      var b = RSV[j];
      if (x >= b.x0 && x <= b.x1 && y >= b.y0 && y <= b.y1 && z >= b.z0 && z <= b.z1) { ok = false; break; }
    }
    if (ok) set(x, y, z, blk);
  }
}

// ---------- 贴件 ----------
// def = {w, d, h, build: function(b){ b(lx,ly,lz,block) }}
function stamp(def, x, y, z, dir) {
  var k = DIRK[dir] || 0, vert = (k & 1) === 1;
  var W = vert ? def.d : def.w, D = vert ? def.w : def.d;
  def.build(function (lx, ly, lz, blk) {
    var p = rotOffset(lx, lz, k, def.w, def.d);
    set(x + p[0], y + ly, z + p[1], rotState(blk, k));
  });
  return { x0: x, z0: z, x1: x + W - 1, z1: z + D - 1, w: W, d: D, h: def.h };
}

// ---------- 墙（勒脚 / 墙身 / 压顶 / 窗 / 门洞），一堵墙只在这里生成 ----------
var WALL_SET = {
  base: 'deepslate_bricks', body: 'stone_bricks', cap: 'smooth_quartz',
  trim: 'quartz_slab[type=bottom]', glass: 'glass_pane', jamb: 'quartz_block'
};

// 沿 X 方向的一堵墙（东西向），z 是墙所在平面
function wallX(x0, x1, z, y0, h, o) {
  o = o || {};
  var S = WALL_SET;
  var base = o.base || S.base, body = o.body || S.body, cap = o.cap || S.cap;
  solid(x0, y0, z, x1, y0, z, base);                    // 勒脚
  solid(x0, y0 + 1, z, x1, y0 + h - 2, z, body);        // 墙身
  if (o.win !== false) {
    var step = o.step || 5, ww = o.ww || 2;
    var wy0 = y0 + (o.wy || 3), wy1 = wy0 + (o.wh || 3) - 1;
    for (var x = x0 + 2; x + ww - 1 <= x1 - 2; x += step) {
      // 门口所在的位置不许再开窗，否则窗和门会叠在一起
      if (o.skip && x <= o.skip[1] && x + ww - 1 >= o.skip[0]) continue;
      for (var xx = x; xx < x + ww; xx++) {
        clear(xx, wy0, z, xx, wy1, z);
        set(xx, wy0 - 1, z, S.trim);
      }
      set(x - 1, wy0, z, S.jamb); set(x - 1, wy1, z, S.jamb);
      set(x + ww, wy0, z, S.jamb); set(x + ww, wy1, z, S.jamb);
      OPENS.push({ kind: 'window', x0: x, z0: z, x1: x + ww - 1, z1: z, y0: wy0, y1: wy1, dir: 'ns' });
    }
  }
  solid(x0, y0 + h - 1, z, x1, y0 + h - 1, z, cap);     // 压顶
}

// 沿 Z 方向的一堵墙（南北向），x 是墙所在平面
function wallZ(z0, z1, x, y0, h, o) {
  o = o || {};
  var S = WALL_SET;
  var base = o.base || S.base, body = o.body || S.body, cap = o.cap || S.cap;
  solid(x, y0, z0, x, y0, z1, base);
  solid(x, y0 + 1, z0, x, y0 + h - 2, z1, body);
  if (o.win !== false) {
    var step = o.step || 5, ww = o.ww || 2;
    var wy0 = y0 + (o.wy || 3), wy1 = wy0 + (o.wh || 3) - 1;
    for (var z = z0 + 2; z + ww - 1 <= z1 - 2; z += step) {
      if (o.skip && z <= o.skip[1] && z + ww - 1 >= o.skip[0]) continue;
      for (var zz = z; zz < z + ww; zz++) {
        clear(x, wy0, zz, x, wy1, zz);
        set(x, wy0 - 1, zz, S.trim);
      }
      set(x, wy0, z - 1, S.jamb); set(x, wy1, z - 1, S.jamb);
      set(x, wy0, z + ww, S.jamb); set(x, wy1, z + ww, S.jamb);
      OPENS.push({ kind: 'window', x0: x, z0: z, x1: x, z1: z + ww - 1, y0: wy0, y1: wy1, dir: 'ew' });
    }
  }
  solid(x, y0 + h - 1, z0, x, y0 + h - 1, z1, cap);
}

// 门洞：挖 2 高 1/2 宽，补门套（倒扣楼梯当楣，石英当框），并登记
function doorX(x, z, y0, w, name) {
  w = w || 2;
  clear(x, y0 + 1, z, x + w - 1, y0 + 3, z);
  for (var i = 0; i < w; i++) set(x + i, y0 + 4, z, 'quartz_stairs[facing=north,half=top]');
  set(x - 1, y0 + 1, z, 'quartz_block'); set(x - 1, y0 + 2, z, 'quartz_block');
  set(x + w, y0 + 1, z, 'quartz_block'); set(x + w, y0 + 2, z, 'quartz_block');
  set(x, y0, z, 'smooth_quartz'); set(x + w - 1, y0, z, 'smooth_quartz');   // 门槛
  OPENS.push({ kind: 'door', x0: x, z0: z, x1: x + w - 1, z1: z, y0: y0, y1: y0 + 3, dir: 'ns' });
}
function doorZ(z, x, y0, w, name) {
  w = w || 2;
  clear(x, y0 + 1, z, x, y0 + 3, z + w - 1);
  for (var i = 0; i < w; i++) set(x, y0 + 4, z + i, 'quartz_stairs[facing=east,half=top]');
  set(x, y0 + 1, z - 1, 'quartz_block'); set(x, y0 + 2, z - 1, 'quartz_block');
  set(x, y0 + 1, z + w, 'quartz_block'); set(x, y0 + 2, z + w, 'quartz_block');
  OPENS.push({ kind: 'door', x0: x, z0: z, x1: x, z1: z + w - 1, y0: y0, y1: y0 + 3, dir: 'ew' });
}

// ---------- 楼梯 ----------
// 直跑梯：从 (x,y,z) 沿 dir 走 steps 级，每级升 1
function stair(name, x, y, z, dir, steps, o) {
  o = o || {};
  var d = DIRV[dir], f = DIRF[dir];
  var mat = o.mat || 'stone_brick_stairs', under = o.under || 'stone_bricks';
  var W = o.width || 1;                       // 梯宽：1 太窄，主梯至少 3
  var px = d[0] === 0 ? 1 : 0, pz = d[1] === 0 ? 1 : 0;
  for (var i = 0; i < steps; i++) {
    var sx = x + d[0] * i, sz = z + d[1] * i;
    // 整个梯宽一起挖（含头顶 2 格），再铺台阶
    clear(sx, y + i, sz, sx + px * (W - 1), y + i + 2, sz + pz * (W - 1));
    for (var k = 0; k < W; k++) {
      set(sx + px * k, y + i, sz + pz * k, mat + '[facing=' + f + ',half=bottom]');
      if (i > 0) solid(sx + px * k, y, sz + pz * k, sx + px * k, y + i - 1, sz + pz * k, under);
      mustBeAir(sx + px * k, y + i + 1, sz + pz * k, sx + px * k, y + i + 2, sz + pz * k);
    }
  }
  var ex = x + d[0] * (steps - 1), ez = z + d[1] * (steps - 1);
  reserve(name, Math.min(x, ex), y, Math.min(z, ez),
    Math.max(x, ex) + px * (W - 1), y + steps + 2, Math.max(z, ez) + pz * (W - 1));
  // 两侧扶手
  if (o.rail !== false) {
    for (var j = 0; j < steps; j++) {
      var rx = x + d[0] * j, rz = z + d[1] * j;
      var px = d[0] === 0 ? rx - 1 : rx, pz = d[1] === 0 ? rz - 1 : rz;
      set(px, y + j + 1, pz, 'spruce_fence');
      set(px, y + j + 2, pz, 'spruce_fence');
    }
  }
}

// 折返梯（包住一个 3×3 井）：上、转、上
function stairSwitch(name, x, y, z, dir, halfFloor) {
  var d = DIRV[dir], f = DIRF[dir];
  var run = Math.floor((halfFloor - 1) / 2);
  for (var i = 0; i < run; i++) {
    var sx = x + d[0] * i, sz = z + d[1] * i;
    clear(sx, y + i, sz, sx, y + i + 2, sz);
    set(sx, y + i, sz, 'stone_brick_stairs[facing=' + f + ',half=bottom]');
    if (i) solid(sx, y, sz, sx, y + i - 1, sz, 'stone_bricks');
  }
  reserve(name, x - 2, y, z - 2, x + 2, y + halfFloor + 3, z + 2);
}

// ---------- 灯 ----------
function lamp(x, y, z) { set(x, y, z, 'sea_lantern'); }
function lanternDown(x, y, z) {
  set(x, y, z, 'chain');
  set(x, y - 1, z, 'lantern[hanging=true]');
}
function lampRow(x0, x1, z, y, step) {
  for (var x = x0; x <= x1; x += (step || 8)) lamp(x, y, z);
}

// ---------- 房间 ----------
// 一个房间 = 地面 + 四壁 + 天花，门开在指定墙上，窗由墙自己排
// opt: {h, dir(门朝向 n/s/e/w), doorAt(门所在一侧的位置), ...}
function room(name, x0, z0, x1, z1, y, opt) {
  opt = opt || {};
  var h = opt.h || 9;                       // 净高 + 1（含天花板）
  var xa = Math.min(x0, x1), xb = Math.max(x0, x1);
  var za = Math.min(z0, z1), zb = Math.max(z0, z1);
  // 哪几面是外墙：只有外墙开窗，内墙（与隔壁共用的）必须实心，否则会出现"满墙玻璃"
  var ext = (opt.ext == null) ? 'ns' : String(opt.ext);   // 传 '' 表示四面都不开窗，别回退成 'ns'
  function side(c) { return ext.indexOf(c) >= 0; }
  // 地板
  var dx0 = Math.floor((xa + xb) / 2) - 1, dz0 = Math.floor((za + zb) / 2) - 1;
  var dDir = opt.dir || 's';
  var skipS = dDir === 's' ? [dx0 - 1, dx0 + 2] : null;
  var skipN = dDir === 'n' ? [dx0 - 1, dx0 + 2] : null;
  var skipE = dDir === 'e' ? [dz0 - 1, dz0 + 2] : null;
  var skipW = dDir === 'w' ? [dz0 - 1, dz0 + 2] : null;
  solid(xa, y, za, xb, y, zb, opt.floor || 'polished_andesite');
  // 四周墙（先砌实，门窗再挖）
  wallX(xa, xb, za, y, h, { base: opt.base, body: opt.body, cap: opt.cap, win: side('n'), step: opt.step, skip: skipN });
  wallX(xa, xb, zb, y, h, { base: opt.base, body: opt.body, cap: opt.cap, win: side('s'), step: opt.step, skip: skipS });
  wallZ(za, zb, xa, y, h, { base: opt.base, body: opt.body, cap: opt.cap, win: side('w'), step: opt.step, skip: skipW });
  wallZ(za, zb, xb, y, h, { base: opt.base, body: opt.body, cap: opt.cap, win: side('e'), step: opt.step, skip: skipE });
  // 天花
  solid(xa, y + h - 1, za, xb, y + h - 1, zb, opt.ceil || 'smooth_quartz');
  // 室内地面材质
  solid(xa + 1, y, za + 1, xb - 1, y, zb - 1, opt.inner || 'smooth_stone');
  // 门：默认开在 +Z 墙中间；opt.noDoor=true 则完全不自动开门
  var dx = dx0, dz = dz0;
  if (!opt.noDoor) {
  if ((opt.dir || 's') === 's') doorX(dx, zb, y, 2, name + '门');
  if (opt.dir === 'n') doorX(dx, za, y, 2, name + '门');
  if (opt.dir === 'e') doorZ(dz, xb, y, 2, name + '门');
  if (opt.dir === 'w') doorZ(dz, xa, y, 2, name + '门');
  }
  // 室内灯：沿中线
  for (var lx = xa + 4; lx <= xb - 4; lx += 8) {
    var lz = Math.floor((za + zb) / 2);
    lanternDown(lx, y + h - 2, lz);
  }
  ROOMS.push({ n: name, x0: xa, z0: za, x1: xb, z1: zb, y: y, h: h, dir: opt.dir || 's' });
  return { x0: xa, z0: za, x1: xb, z1: zb, y: y, h: h };
}

// ---------- 家具摆放（带避让：门后 2 格不放） ----------
function nearDoor(x, z) {
  for (var i = 0; i < OPENS.length; i++) {
    var o = OPENS[i];
    if (x >= o.x0 - 2 && x <= o.x1 + 2 && z >= o.z0 - 2 && z <= o.z1 + 2) return true;
  }
  return false;
}
// 在房间内找一个不压门、不贴墙的空位，返回 {x,z}
function seat(root, lx, lz) { return { x: root.x0 + lx, z: root.z0 + lz }; }

// lib/ring.js —— 环形扇区：先砌实心环带，再把每间房从里面"挖"出来
// 为什么要挖而不是画：画墙一定会在房间交界处留缝；挖出来的墙是同一块实体，天然连续。

// 遍历某个扇区（楔形 ∩ 圆环）落在每一列 x 上的 z 区间
function sectorCells(cx, cz, rIn, rOut, a0, a1, fn) {
  var full = (a1 - a0) >= 2 * Math.PI - 1e-6;   // 整环（单扇区试验用），不加楔形约束
  var d0x = Math.cos(a0), d0z = Math.sin(a0);
  var d1x = Math.cos(a1), d1z = Math.sin(a1);
  for (var x = -Math.ceil(rOut); x <= Math.ceil(rOut); x++) {
    var o2 = rOut * rOut - x * x;
    if (o2 < 0) continue;
    var zo = Math.sqrt(o2), segs = [];
    if (Math.abs(x) < rIn) {
      var zi = Math.sqrt(Math.max(0, rIn * rIn - x * x));
      if (zi < zo) { segs.push([zi, zo]); segs.push([-zo, -zi]); }
    } else {
      segs.push([-zo, zo]);
    }
    for (var i = 0; i < segs.length; i++) {
      var lo = segs[i][0], hi = segs[i][1], ok = true;
      if (!full) {
        // cross(d0, p) >= 0  →  d0x*z >= d0z*x
        if (d0x > 1e-9) lo = Math.max(lo, d0z * x / d0x);
        else if (d0x < -1e-9) hi = Math.min(hi, d0z * x / d0x);
        else if (-d0z * x < 0) ok = false;
        // cross(d1, p) <= 0  →  d1x*z <= d1z*x
        if (d1x > 1e-9) hi = Math.min(hi, d1z * x / d1x);
        else if (d1x < -1e-9) lo = Math.max(lo, d1z * x / d1x);
        else if (d1z * x < 0) ok = false;
      }
      if (!ok) continue;
      var l = Math.ceil(lo), r = Math.floor(hi);
      if (l <= r) fn(x, l, r);
    }
  }
}

// 一层环形台地：实心环 → 挖 12 间楔形房 → 铺地/天花 → 开窗 → 开径向门
function ringLevel(cx, cz, rIn, rOut, y, h, nSect, opt) {
  opt = opt || {};
  var body = opt.body || 'stone_bricks';
  var floor = opt.floor || 'polished_andesite';
  var ceil = opt.ceil || 'smooth_quartz';
  var seam = opt.seam == null ? 1 : opt.seam;

  // 1) 实心环带（一层一层填，保证上下一致）
  for (var x = -rOut; x <= rOut; x++) {
    var o2 = rOut * rOut - x * x;
    if (o2 < 0) continue;
    var zo = Math.sqrt(o2);
    if (Math.abs(x) < rIn) {
      var zi = Math.sqrt(Math.max(0, rIn * rIn - x * x));
      if (zi >= zo) continue;
      solid(cx + x, y, cz - Math.floor(zo), cx + x, y + h - 1, cz - Math.ceil(zi), body);
      solid(cx + x, y, cz + Math.ceil(zi), cx + x, y + h - 1, cz + Math.floor(zo), body);
    } else {
      solid(cx + x, y, cz - Math.floor(zo), cx + x, y + h - 1, cz + Math.floor(zo), body);
    }
  }

  // 2) 逐扇区挖房间
  var rooms = [], da = 2 * Math.PI / nSect;
  for (var s = 0; s < nSect; s++) {
    var a0 = s * da, a1 = (s + 1) * da;
    // 收缩：内弧留 1、外弧留 1、两侧径向各留 seam；单扇区整环试验时不收缩角度
    var padA = (seam + 0.6) / ((rIn + rOut) / 2);
    var aa0 = (nSect === 1) ? 0 : a0 + padA;
    var aa1 = (nSect === 1) ? 2 * Math.PI : a1 - padA;
    sectorCells(cx, cz, rIn + 1, rOut - 1, aa0, aa1, function (x, lo, hi) {
      clear(cx + x, y + 1, cz + lo, cx + x, y + (opt.open ? h - 1 : h - 2), cz + hi);
      fill(cx + x, y, cz + lo, cx + x, y, cz + hi, floor);
      if (!opt.open) fill(cx + x, y + h - 1, cz + lo, cx + x, y + h - 1, cz + hi, ceil);
    });

    // 3) 外弧开窗（沿弧每 7 格一扇，2 宽 3 高）
    var wy0 = y + 4, wy1 = wy0 + 2;
    sectorCells(cx, cz, rOut - 1, rOut, a0 + padA, a1 - padA, function (x, lo, hi) {
      if (((x + 1000) % 7) > 1) return;
      clear(cx + x, wy0, cz + lo, cx + x, wy1, cz + hi);
    });

    // 4) 内弧开窗（朝中庭）
    sectorCells(cx, cz, rIn, rIn + 1, a0 + padA, a1 - padA, function (x, lo, hi) {
      if (((x + 1000) % 9) > 1) return;
      clear(cx + x, wy0, cz + lo, cx + x, wy1, cz + hi);
    });

    rooms.push({
      n: '扇' + s + '@' + y, cx: cx, cz: cz, rIn: rIn, rOut: rOut,
      a0: a0, a1: a1, y: y, h: h, poly: true, open: !!opt.open
    });
    ROOMS.push(rooms[rooms.length - 1]);
  }

  // 5) 径向门：相邻两扇之间挖一个 2×3 的洞
  for (var t = 0; t < nSect; t++) {
    var a = t * da, rm = (rIn + rOut) / 2;
    var px = Math.round(cx + rm * Math.cos(a)), pz = Math.round(cz + rm * Math.sin(a));
    clear(px - 1, y + 1, pz - 1, px + 1, y + 3, pz + 1);
    set(px, y + 4, pz, 'quartz_stairs[facing=north,half=top]');
    OPENS.push({ kind: 'door', x0: px - 1, z0: pz - 1, x1: px + 1, z1: pz + 1, y0: y, y1: y + 3 });
  }
  return rooms;
}

// 极坐标 → 世界坐标
function pol(cx, cz, r, a) { return { x: Math.round(cx + r * Math.cos(a)), z: Math.round(cz + r * Math.sin(a)) }; }
// 朝向圆心（把家具正面朝内摆）
function dirToCenter(a) {
  var dx = -Math.cos(a), dz = -Math.sin(a);
  if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? 'e' : 'w';
  return dz > 0 ? 's' : 'n';
}

// lib/hall.js —— 按建筑常识重做一层：环形走廊 + 内外两排房 + 独立楼梯厅 + 大门
// 分区（半径）：内房带 rIn+1 .. rc0-1 ｜ 走廊 rc0 .. rc1 ｜ 外房带 rc1+1 .. rOut-1
// 每层只有 4 个楼梯厅（不是每间房一部梯），位置在四个正方向

var WALK_POINTS = [], WALK_START = null;   // 给 walk-check.js 用：起点 + 必到检查点

function carveBand(cx, cz, r0, r1, a0, a1, y, h, floorBlk, ceilBlk) {
  sectorCells(cx, cz, r0, r1, a0, a1, function (x, lo, hi) {
    clear(cx + x, y + 1, cz + lo, cx + x, y + h - 2, cz + hi);
    fill(cx + x, y, cz + lo, cx + x, y, cz + hi, floorBlk);
    fill(cx + x, y + h - 1, cz + lo, cx + x, y + h - 1, cz + hi, ceilBlk);
  });
}

// 一面墙上的门洞：在半径 r 处，朝向角 a，挖 2 宽 3 高
function doorAt(cx, cz, r, a, y, w) {
  w = w || 2;
  var p = pol(cx, cz, r, a);
  for (var dy = 1; dy <= 3; dy++) {
    for (var dx = -w; dx <= w; dx++) clear(p.x + dx, y + dy, p.z - 1, p.x + dx, y + dy, p.z + 1);
  }
  set(p.x, y + 4, p.z, 'quartz_stairs[facing=north,half=top]');
  OPENS.push({ kind: 'door', x0: p.x - w, z0: p.z - 1, x1: p.x + w, z1: p.z + 1, y0: y, y1: y + 4 });
}

function ringFloor(cx, cz, rIn, rOut, y, h, N, opt) {
  opt = opt || {};
  var rc0 = opt.rc0 || Math.round(rIn + (rOut - rIn) * 0.42);
  var rc1 = opt.rc1 || rc0 + 3;
  var body = opt.body || 'stone_bricks';
  var floorIn = opt.floorIn || 'oak_planks';
  var floorOut = opt.floorOut || 'spruce_planks';
  var ceil = opt.ceil || 'spruce_planks';
  var da = 2 * Math.PI / N;
  var padA = 0.9 / rc1;                       // 径向墙厚度
  var open = [];                              // 楼梯厅占的扇区
  (opt.stairs || []).forEach(function (s) { open.push(s); });

  // 1) 实心环
  for (var x = -rOut; x <= rOut; x++) {
    var o2 = rOut * rOut - x * x; if (o2 < 0) continue;
    var zo = Math.sqrt(o2);
    if (Math.abs(x) < rIn) {
      var zi = Math.sqrt(Math.max(0, rIn * rIn - x * x));
      if (zi >= zo) continue;
      solid(cx + x, y, cz - Math.floor(zo), cx + x, y + h - 1, cz - Math.ceil(zi), body);
      solid(cx + x, y, cz + Math.ceil(zi), cx + x, y + h - 1, cz + Math.floor(zo), body);
    } else {
      solid(cx + x, y, cz - Math.floor(zo), cx + x, y + h - 1, cz + Math.floor(zo), body);
    }
  }

  // 2) 环形走廊（整圈挖通）
  carveBand(cx, cz, rc0, rc1, 0, 2 * Math.PI, y, h, 'polished_andesite', 'smooth_quartz');
  // 登记走廊检查点：每扇区中点一个（中点一定在房间里，不会落在径向墙上）
  for (var wp = 0; wp < N; wp++) {
    var pa = pol(cx, cz, Math.round((rc0 + rc1) / 2), (wp + 0.5) * da);
    WALK_POINTS.push({ n: '走廊' + wp + '@y' + y, x: pa.x, y: y + 1, z: pa.z });
  }

  // 3) 内外两排房
  for (var s = 0; s < N; s++) {
    var a0 = s * da + padA, a1 = (s + 1) * da - padA;
    var isStair = open.indexOf(s) >= 0;
    carveBand(cx, cz, rIn + 1, rc0 - 1, a0, a1, y, h,
      isStair ? 'polished_andesite' : (s % 2 ? floorIn : floorOut), ceil);
    carveBand(cx, cz, rc1 + 1, rOut - 1, a0, a1, y, h,
      (s % 2 ? floorOut : floorIn), ceil);
    // 门：内房朝走廊开、外房朝走廊开（楼梯厅也必须开，否则进不去）
    doorAt(cx, cz, rc0, (s + 0.5) * da, y, 1);
    doorAt(cx, cz, rc1, (s + 0.5) * da, y, 1);
    // 内墙勒脚 + 天花线脚
    var am = (s + 0.5) * da;
    var p = pol(cx, cz, rIn + 1, am);
    set(p.x, y + 1, p.z, 'deepslate_bricks');
  }

  // 4) 外墙玻璃窗（一圈）
  var wy0 = y + 4, wy1 = wy0 + 2;
  sectorCells(cx, cz, rOut - 1, rOut, 0, 2 * Math.PI, function (x, lo, hi) {
    if (((x + 1000) % 6) > 1) return;
    for (var yy = wy0; yy <= wy1; yy++) {
      clear(cx + x, yy, cz + lo, cx + x, yy, cz + hi);
      set(cx + x, yy, cz + lo, 'glass_pane');
      set(cx + x, yy, cz + hi, 'glass_pane');
    }
  });
  // 内墙玻璃窗（朝中庭）
  sectorCells(cx, cz, rIn, rIn + 1, 0, 2 * Math.PI, function (x, lo, hi) {
    if (((x + 1000) % 8) > 1) return;
    for (var yy = wy0; yy <= wy1; yy++) {
      clear(cx + x, yy, cz + lo, cx + x, yy, cz + hi);
      set(cx + x, yy, cz + lo, 'glass_pane');
      set(cx + x, yy, cz + hi, 'glass_pane');
    }
  });

  // 5) 楼梯厅只挖空间，梯子最后统一放（否则会被上一层的地板盖住）
  ROOMS.push({ n: '层' + y, cx: cx, cz: cz, rIn: rIn, rOut: rOut, y: y, h: h, poly: true, ring: true });
  return { rc0: rc0, rc1: rc1 };
}

// 楼梯：必须等全部楼层砌完之后再调用，梯子自己会挖穿上一层的楼板
function stairCore(cx, cz, rc0, rIn, y, h, s, N) {
  var da = 2 * Math.PI / N, a = (s + 0.5) * da;
  var p0 = pol(cx, cz, Math.round(rc0 - 2), a), p1 = pol(cx, cz, Math.round(rIn + 3), a);
  var dir = Math.abs(p0.x - p1.x) > Math.abs(p0.z - p1.z)
    ? (p0.x > p1.x ? 'w' : 'e') : (p0.z > p1.z ? 'n' : 's');
  stair('楼梯厅' + s + '@' + y, p0.x, y + 1, p0.z, dir, h, { mat: 'stone_brick_stairs', width: 3 });
}

// 大门：在外墙上开 5 宽 5 高的拱，外面再做雨棚与台阶
function grandDoor(cx, cz, rOut, y, a, w) {
  w = w || 5;
  var p = pol(cx, cz, rOut, a);
  for (var dy = 1; dy <= 5; dy++) {
    for (var dx = -w; dx <= w; dx++) clear(p.x + dx, y + dy, p.z - 2, p.x + dx, y + dy, p.z + 2);
  }
  // 拱顶
  for (var dx2 = -w - 1; dx2 <= w + 1; dx2++) {
    set(p.x + dx2, y + 6, p.z, 'quartz_stairs[facing=north,half=top]');
  }
  // 门柱
  for (var dy2 = 1; dy2 <= 5; dy2++) {
    set(p.x - w - 1, y + dy2, p.z, 'chiseled_quartz_block');
    set(p.x + w + 1, y + dy2, p.z, 'chiseled_quartz_block');
  }
  // 台阶与雨棚
  for (var k = 1; k <= 4; k++) {
    solid(p.x - w, y - k + 1, p.z + 1, p.x + w, y - k + 1, p.z + k + 1, 'smooth_stone');
  }
  solid(p.x - w - 2, y + 7, p.z + 2, p.x + w + 2, y + 7, p.z + 6, 'smooth_quartz');
  for (var k2 = 0; k2 < 4; k2++) {
    set(p.x - w - 2, y + 8 + k2, p.z + 6, 'quartz_pillar');
    set(p.x + w + 2, y + 8 + k2, p.z + 6, 'quartz_pillar');
  }
  OPENS.push({ kind: 'door', x0: p.x - w, z0: p.z - 2, x1: p.x + w, z1: p.z + 2, y0: y, y1: y + 5 });
  var q = pol(cx, cz, rOut - 5, a);
  WALK_START = { x: q.x, y: y + 1, z: q.z };
}

// ============================================================================
// lib/furniture.js —— 家具预制件库（42 件 · 纯数据 · 无 require / import）
// ----------------------------------------------------------------------------
// 接口契约：
//   FB.<key> = { name, w, d, h, pal:[...], build:function(b){ b(lx,ly,lz,block) } }
//   - b() 的坐标：lx 向 +X（东），lz 向 +Z（南），ly 自地面 0
//     必须落在 0<=lx<w、0<=lz<d、0<=ly<h 之内（showcase 会逐块校验，越界即 FAIL）
//   - block 只用原版 1.20.1 方块名，可带 [state=value,...]；每件 ≤5 种
//   - 每件都坐在 ly=0 的地面上；吊件（ceiling:true）例外，见下
//
// 朝向约定（框架照这个转，家具自己绝不要处理朝向）：
//   全部按「正面朝北（-Z）」写：坐面/正面/柜门在 lz=0 一侧，
//   靠背、柜背、床头都在 lz=d-1（南）一侧。
//   楼梯的 facing 指「高的那一侧」，所以朝北家具的靠背一律 facing=south；
//   朝北家具的柜门（open=true 的活板门）竖直贴在 facing 的反面，
//   柜体在南边，所以写 facing=north，门板正好压在柜体北脸上。
//   框架（lib/core.js 的 stamp）用 rotOffset + rotState 把整件连 facing 一起转。
//
// 吊件：ceiling:true 表示「顶面对齐天花板」摆放（y = 天花 - h），
//   本地 ly 仍然向上、ly=0 是最低那一格。吊灯里 ly=h-1 是贴天花的一层。
// ============================================================================

var FB = {};

// ============================================================================
// 一、坐具
// ============================================================================

// 单人椅 · 1×2×2 · 榉木座面 + 云杉楼梯靠背
FB.chair = {
  name: '单人椅',
  w: 1, d: 2, h: 2,
  pal: ['oak_slab', 'spruce_stairs'],
  build: function (b) {
    b(0, 0, 0, 'oak_slab[type=bottom]');                    // 坐面（0.5 高）
    b(0, 0, 1, 'spruce_stairs[facing=south,half=bottom]');  // 靠背：高的一侧朝南（背面）
    b(0, 1, 1, 'oak_slab[type=bottom]');                    // 靠背顶横板（1.5）
  }
};

// 双人沙发 · 2×2×2 · 木靠背框 + 白羊毛软垫
FB.sofa = {
  name: '双人沙发',
  w: 2, d: 2, h: 2,
  pal: ['oak_slab', 'dark_oak_planks', 'white_wool'],
  build: function (b) {
    for (var x = 0; x < 2; x++) b(x, 0, 0, 'oak_slab[type=bottom]');    // 坐垫
    for (var x2 = 0; x2 < 2; x2++) b(x2, 0, 1, 'dark_oak_planks');      // 靠背木框
    for (var x3 = 0; x3 < 2; x3++) b(x3, 1, 1, 'white_wool');           // 靠背软垫
  }
};

// 三人长凳 · 3×2×2 · 条形座面 + 低靠背
FB.bench = {
  name: '三人长凳',
  w: 3, d: 2, h: 2,
  pal: ['oak_slab', 'spruce_stairs'],
  build: function (b) {
    var x;
    for (x = 0; x < 3; x++) b(x, 0, 0, 'oak_slab[type=bottom]');                    // 座面
    for (x = 0; x < 3; x++) b(x, 0, 1, 'spruce_stairs[facing=south,half=bottom]');  // 靠背下段
    for (x = 0; x < 3; x++) b(x, 1, 1, 'oak_slab[type=bottom]');                    // 靠背顶板
  }
};

// 王座 · 2×2×3 · 石英座 + 红羊毛靠垫 + 金冠（主题色：白石/深木/红/金）
FB.throne = {
  name: '王座',
  w: 2, d: 2, h: 3,
  pal: ['quartz_block', 'dark_oak_planks', 'red_wool', 'gold_block', 'red_carpet'],
  build: function (b) {
    var x;
    for (x = 0; x < 2; x++) b(x, 0, 0, 'quartz_block');    // 座箱
    for (x = 0; x < 2; x++) b(x, 0, 1, 'dark_oak_planks'); // 背板下段
    for (x = 0; x < 2; x++) b(x, 1, 1, 'red_wool');        // 靠垫
    for (x = 0; x < 2; x++) b(x, 2, 1, 'gold_block');      // 金冠
    for (x = 0; x < 2; x++) b(x, 1, 0, 'red_carpet');      // 座垫
  }
};

// 台阶式看台座 · 4×3×2 · 三级递升（0.5 / 1.0 / 1.5）
FB.bleacher = {
  name: '台阶式看台座',
  w: 4, d: 3, h: 2,
  pal: ['oak_slab', 'spruce_planks'],
  build: function (b) {
    var x;
    for (x = 0; x < 4; x++) b(x, 0, 0, 'oak_slab[type=bottom]');   // 前排 0.5
    for (x = 0; x < 4; x++) b(x, 0, 1, 'spruce_planks');           // 中排 1.0
    for (x = 0; x < 4; x++) b(x, 0, 2, 'spruce_planks');           // 后排座箱
    for (x = 0; x < 4; x++) b(x, 1, 2, 'oak_slab[type=bottom]');   // 后排座面 1.5
  }
};

// ============================================================================
// 二、桌台
// ============================================================================

// 餐桌 · 4×2×2 · 四角深木栅栏腿 + 4×2 半砖台面（台面高 1.5）
FB.dining_table = {
  name: '餐桌',
  w: 4, d: 2, h: 2,
  pal: ['dark_oak_fence', 'oak_slab'],
  build: function (b) {
    b(0, 0, 0, 'dark_oak_fence'); b(3, 0, 0, 'dark_oak_fence');   // 腿
    b(0, 0, 1, 'dark_oak_fence'); b(3, 0, 1, 'dark_oak_fence');
    var x, z;
    for (x = 0; x < 4; x++) for (z = 0; z < 2; z++) b(x, 1, z, 'oak_slab[type=bottom]'); // 台面
  }
};

// 书桌 · 3×1×2 · 两条栅栏腿 + 中间一个桶当抽屉
FB.desk = {
  name: '书桌',
  w: 3, d: 1, h: 2,
  pal: ['spruce_fence', 'barrel', 'oak_slab'],
  build: function (b) {
    b(0, 0, 0, 'spruce_fence'); b(2, 0, 0, 'spruce_fence');   // 腿
    b(1, 0, 0, 'barrel[facing=north]');                       // 抽屉（正面朝北）
    for (var x = 0; x < 3; x++) b(x, 1, 0, 'oak_slab[type=bottom]');  // 桌面
  }
};

// 圆茶几 · 3×3×2 · 十字柱身 + 九宫格削角近似圆（四角空）
FB.tea_table = {
  name: '圆茶几',
  w: 3, d: 3, h: 2,
  pal: ['oak_planks', 'oak_slab'],
  build: function (b) {
    var pts = [[1, 1], [1, 0], [0, 1], [2, 1], [1, 2]];   // 中心 + 四边中点 = 十字
    var i, p;
    for (i = 0; i < pts.length; i++) { p = pts[i]; b(p[0], 0, p[1], 'oak_planks'); }   // 柱身
    for (i = 0; i < pts.length; i++) { p = pts[i]; b(p[0], 1, p[1], 'oak_slab[type=bottom]'); } // 台面
  }
};

// 吧台 · 3×1×2 · 深木柜体 + 石英台面 + 一端酒桶
FB.bar_counter = {
  name: '吧台',
  w: 3, d: 1, h: 2,
  pal: ['dark_oak_planks', 'barrel', 'quartz_slab'],
  build: function (b) {
    b(0, 0, 0, 'dark_oak_planks'); b(1, 0, 0, 'dark_oak_planks');
    b(2, 0, 0, 'barrel[facing=north]');                       // 端头酒桶
    for (var x = 0; x < 3; x++) b(x, 1, 0, 'quartz_slab[type=bottom]');
  }
};

// 工作台面 · 3×1×2 · 石墩 + 石台面 + 中间工具桶
FB.work_surface = {
  name: '工作台面',
  w: 3, d: 1, h: 2,
  pal: ['stone_bricks', 'barrel', 'smooth_stone_slab'],
  build: function (b) {
    b(0, 0, 0, 'stone_bricks'); b(2, 0, 0, 'stone_bricks');
    b(1, 0, 0, 'barrel[facing=north]');
    for (var x = 0; x < 3; x++) b(x, 1, 0, 'smooth_stone_slab[type=bottom]');
  }
};

// ============================================================================
// 三、收纳
// ============================================================================

// 书架 · 2×1×3 · 深木板底座 + 双层书架 + 石英顶檐（整套书城都用石英压边）；1 格深，两侧都见书（双面可用）
FB.bookshelf = {
  name: '书架',
  w: 2, d: 1, h: 3,
  pal: ['dark_oak_planks', 'bookshelf', 'quartz_slab'],
  build: function (b) {
    var x;
    for (x = 0; x < 2; x++) b(x, 0, 0, 'dark_oak_planks');          // 底箱
    for (x = 0; x < 2; x++) b(x, 1, 0, 'bookshelf');                // 书层
    for (x = 0; x < 2; x++) b(x, 2, 0, 'quartz_slab[type=bottom]'); // 顶檐
  }
};

// 衣柜 · 2×2×4 · 柜体占南 1 格深，北侧一整片活板门当柜门（占地 2×2 含门板）
FB.wardrobe = {
  name: '衣柜',
  w: 2, d: 2, h: 4,
  pal: ['spruce_planks', 'spruce_trapdoor', 'dark_oak_planks'],
  build: function (b) {
    var x, y;
    for (x = 0; x < 2; x++) for (y = 0; y < 3; y++) b(x, y, 1, 'spruce_planks');                              // 柜体
    for (x = 0; x < 2; x++) for (y = 0; y < 3; y++) b(x, y, 0, 'spruce_trapdoor[open=true,facing=north,half=bottom]'); // 柜门
    for (x = 0; x < 2; x++) b(x, 3, 1, 'dark_oak_planks');       // 顶冠
  }
};

// 橱柜 · 2×2×3 · 两层柜 + 2×2 石英台面（台面略出檐 1 格）
FB.cupboard = {
  name: '橱柜',
  w: 2, d: 2, h: 3,
  pal: ['spruce_planks', 'spruce_trapdoor', 'quartz_slab'],
  build: function (b) {
    var x, y, z;
    for (x = 0; x < 2; x++) for (y = 0; y < 2; y++) b(x, y, 1, 'spruce_planks');
    for (x = 0; x < 2; x++) for (y = 0; y < 2; y++) b(x, y, 0, 'spruce_trapdoor[open=true,facing=north,half=bottom]');
    for (x = 0; x < 2; x++) for (z = 0; z < 2; z++) b(x, 2, z, 'quartz_slab[type=bottom]');
  }
};

// 箱子堆 · 2×2×2 · 底层四只单箱、上层两只箱 + 一只立桶
FB.chest_pile = {
  name: '箱子堆',
  w: 2, d: 2, h: 2,
  pal: ['chest', 'barrel'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 2; x++) for (z = 0; z < 2; z++) b(x, 0, z, 'chest[facing=north,type=single]');
    for (x = 0; x < 2; x++) b(x, 1, 1, 'chest[facing=north,type=single]');
    b(0, 1, 0, 'barrel[facing=up]');
  }
};

// 酒架 · 2×1×3 · 木底座 + 两只横放酒桶 + 顶板
FB.wine_rack = {
  name: '酒架',
  w: 2, d: 1, h: 3,
  pal: ['dark_oak_planks', 'barrel', 'oak_slab'],
  build: function (b) {
    var x;
    for (x = 0; x < 2; x++) b(x, 0, 0, 'dark_oak_planks');
    for (x = 0; x < 2; x++) b(x, 1, 0, 'barrel[facing=north]');       // 横放酒桶
    for (x = 0; x < 2; x++) b(x, 2, 0, 'oak_slab[type=bottom]');      // 顶板
  }
};

// 铁砧工具台 · 2×2×2 · 石砧台 + 铁砧，旁边锻造台 + 砂轮，后排工具桶
FB.smith_stand = {
  name: '铁砧工具台',
  w: 2, d: 2, h: 2,
  pal: ['stone_bricks', 'anvil', 'smithing_table', 'grindstone', 'barrel'],
  build: function (b) {
    b(0, 0, 0, 'stone_bricks');                        // 砧台
    b(0, 1, 0, 'anvil[facing=north]');                 // 铁砧
    b(1, 0, 0, 'smithing_table');                      // 锻造台
    b(1, 1, 0, 'grindstone[face=floor,facing=north]'); // 砂轮
    b(0, 0, 1, 'barrel[facing=north]');                // 工具桶
  }
};

// ============================================================================
// 四、卧具（全程不用床）
// ============================================================================

// 地铺 · 2×3×2 · 木床板 + 羊毛枕 + 白地毯褥（地毯直接压在地板面上）
FB.floor_bed = {
  name: '地铺',
  w: 2, d: 3, h: 2,
  pal: ['oak_planks', 'white_wool', 'white_carpet'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 2; x++) for (z = 0; z < 3; z++) b(x, 0, z, 'oak_planks');   // 床板
    for (x = 0; x < 2; x++) b(x, 1, 0, 'white_wool');                            // 枕
    for (x = 0; x < 2; x++) for (z = 1; z < 3; z++) b(x, 1, z, 'white_carpet');  // 褥
  }
};

// 榻 · 3×2×2 · 深木榻身 + U 形羊毛扶手/靠背 + 中间白地毯
FB.daybed = {
  name: '榻',
  w: 3, d: 2, h: 2,
  pal: ['dark_oak_planks', 'white_wool', 'white_carpet'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 3; x++) for (z = 0; z < 2; z++) b(x, 0, z, 'dark_oak_planks');  // 榻身
    b(0, 1, 0, 'white_wool'); b(2, 1, 0, 'white_wool');   // 两侧扶手
    b(1, 1, 0, 'white_carpet');                            // 中垫
    for (x = 0; x < 3; x++) b(x, 1, 1, 'white_wool');      // 靠背
  }
};

// 屏风 · 3×1×3 · 木框 + 中间白羊毛纸面
FB.screen = {
  name: '屏风',
  w: 3, d: 1, h: 3,
  pal: ['dark_oak_planks', 'white_wool', 'oak_slab'],
  build: function (b) {
    var x;
    for (x = 0; x < 3; x++) b(x, 0, 0, 'dark_oak_planks');           // 底座
    b(0, 1, 0, 'dark_oak_planks'); b(2, 1, 0, 'dark_oak_planks');    // 侧框
    b(1, 1, 0, 'white_wool');                                        // 纸面
    for (x = 0; x < 3; x++) b(x, 2, 0, 'oak_slab[type=bottom]');     // 顶框
  }
};

// ============================================================================
// 五、餐厨
// ============================================================================

// 熔炉灶台 · 3×1×2 · 两炉一烟熏炉朝北 + 石台面
FB.furnace_stove = {
  name: '熔炉灶台',
  w: 3, d: 1, h: 2,
  pal: ['furnace', 'smoker', 'smooth_stone_slab'],
  build: function (b) {
    b(0, 0, 0, 'furnace[facing=north]');
    b(1, 0, 0, 'furnace[facing=north]');
    b(2, 0, 0, 'smoker[facing=north]');
    for (var x = 0; x < 3; x++) b(x, 1, 0, 'smooth_stone_slab[type=bottom]');
  }
};

// 水池 · 2×1×2 · 石英台 + 盛水炼药锅
FB.sink = {
  name: '水池',
  w: 2, d: 1, h: 2,
  pal: ['quartz_block', 'water_cauldron', 'quartz_slab'],
  build: function (b) {
    b(0, 0, 0, 'quartz_block'); b(1, 0, 0, 'quartz_block');
    b(0, 1, 0, 'water_cauldron');                 // 水槽
    b(1, 1, 0, 'quartz_slab[type=bottom]');       // 台面
  }
};

// 餐具架 · 2×2×3 · 深木餐边柜 + 后立板上的木搁板，前面摆陶罐与餐具桶
FB.dish_rack = {
  name: '餐具架',
  w: 2, d: 2, h: 3,
  pal: ['dark_oak_planks', 'decorated_pot', 'barrel', 'oak_slab'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 2; x++) for (z = 0; z < 2; z++) b(x, 0, z, 'dark_oak_planks');  // 柜体
    for (x = 0; x < 2; x++) b(x, 1, 1, 'dark_oak_planks');                        // 后立板
    for (x = 0; x < 2; x++) b(x, 2, 1, 'oak_slab[type=bottom]');                  // 后搁板
    b(0, 1, 0, 'decorated_pot');                                                  // 陶罐
    b(1, 1, 0, 'barrel[facing=north]');                                           // 餐具桶
  }
};

// ============================================================================
// 六、装饰
// ============================================================================

// 落地灯 · 1×1×4 · 石英底座 + 双段灯杆 + 灯笼
FB.floor_lamp = {
  name: '落地灯',
  w: 1, d: 1, h: 4,
  pal: ['quartz_block', 'dark_oak_fence', 'lantern'],
  build: function (b) {
    b(0, 0, 0, 'quartz_block');        // 底座
    b(0, 1, 0, 'dark_oak_fence');      // 灯杆
    b(0, 2, 0, 'dark_oak_fence');
    b(0, 3, 0, 'lantern[hanging=false]');  // 灯
  }
};

// 吊灯 · 3×3×2 · ceiling:true（顶面贴天花）· 十字五盏：上面一层锁链、下面一层吊灯笼
FB.chandelier = {
  name: '吊灯',
  w: 3, d: 3, h: 2,
  ceiling: true,
  pal: ['chain', 'lantern'],
  build: function (b) {
    var pts = [[1, 1], [0, 1], [2, 1], [1, 0], [1, 2]];
    var i, p;
    for (i = 0; i < pts.length; i++) { p = pts[i]; b(p[0], 1, p[1], 'chain[axis=y]'); }            // 贴天花的链
    for (i = 0; i < pts.length; i++) { p = pts[i]; b(p[0], 0, p[1], 'lantern[hanging=true]'); }     // 吊灯笼
  }
};

// 烛台 · 1×1×3 · 石英座 + 木柱 + 白蜡烛
FB.candlestick = {
  name: '烛台',
  w: 1, d: 1, h: 3,
  pal: ['smooth_quartz', 'dark_oak_fence', 'white_candle'],
  build: function (b) {
    b(0, 0, 0, 'smooth_quartz');                        // 座
    b(0, 1, 0, 'dark_oak_fence');                       // 柱
    b(0, 2, 0, 'white_candle[candles=1,lit=true]');     // 烛
  }
};

// 雕像座 · 2×2×4 · 石基 + 石英台 + 石英雕像 + 金冠
FB.statue = {
  name: '雕像座',
  w: 2, d: 2, h: 4,
  pal: ['stone_bricks', 'smooth_quartz', 'quartz_block', 'gold_block'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 2; x++) for (z = 0; z < 2; z++) b(x, 0, z, 'stone_bricks');      // 基座
    for (x = 0; x < 2; x++) for (z = 0; z < 2; z++) b(x, 1, z, 'smooth_quartz');     // 台
    b(0, 2, 0, 'quartz_block');    // 雕像
    b(0, 3, 0, 'gold_block');      // 冠
  }
};

// 喷泉小件 · 3×3×3 · 石砌水池 + 中心水柱 + 海晶灯
FB.fountain = {
  name: '喷泉小件',
  w: 3, d: 3, h: 3,
  pal: ['stone_bricks', 'water', 'quartz_block', 'sea_lantern'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 3; x++) for (z = 0; z < 3; z++) {
      b(x, 0, z, (x === 1 && z === 1) ? 'water' : 'stone_bricks');   // 池底
    }
    b(1, 1, 1, 'quartz_block');     // 中心水柱
    b(1, 2, 1, 'sea_lantern');      // 顶灯
  }
};

// 地毯 · 3×3×1 · 红毯包边 + 白毯心
FB.rug = {
  name: '地毯',
  w: 3, d: 3, h: 1,
  pal: ['red_carpet', 'white_carpet'],
  build: function (b) {
    for (var x = 0; x < 3; x++) for (var z = 0; z < 3; z++) {
      b(x, 0, z, (x === 1 && z === 1) ? 'white_carpet' : 'red_carpet');
    }
  }
};

// 盆栽·小 · 1×1×2 · 花盆 + 橡树叶
FB.plant_small = {
  name: '盆栽·小',
  w: 1, d: 1, h: 2,
  pal: ['flower_pot', 'oak_leaves'],
  build: function (b) {
    b(0, 0, 0, 'flower_pot');
    b(0, 1, 0, 'oak_leaves[persistent=true]');
  }
};

// 盆栽·垂枝 · 1×1×3 · 花盆 + 双层杜鹃叶
FB.plant_bush = {
  name: '盆栽·垂枝',
  w: 1, d: 1, h: 3,
  pal: ['flower_pot', 'azalea_leaves', 'flowering_azalea_leaves'],
  build: function (b) {
    b(0, 0, 0, 'flower_pot');
    b(0, 1, 0, 'azalea_leaves[persistent=true]');
    b(0, 2, 0, 'flowering_azalea_leaves[persistent=true]');
  }
};

// 盆栽·树 · 1×1×4 · 花盆 + 两段木干 + 树冠
FB.plant_tree = {
  name: '盆栽·树',
  w: 1, d: 1, h: 4,
  pal: ['flower_pot', 'dark_oak_fence', 'oak_leaves'],
  build: function (b) {
    b(0, 0, 0, 'flower_pot');
    b(0, 1, 0, 'dark_oak_fence');   // 干
    b(0, 2, 0, 'dark_oak_fence');
    b(0, 3, 0, 'oak_leaves[persistent=true]');
  }
};

// 花架 · 2×1×4 · 木架两层 + 两盆 + 一株树冠
FB.plant_stand = {
  name: '花架',
  w: 2, d: 1, h: 4,
  pal: ['dark_oak_planks', 'flower_pot', 'oak_leaves'],
  build: function (b) {
    var x, y;
    for (x = 0; x < 2; x++) for (y = 0; y < 2; y++) b(x, y, 0, 'dark_oak_planks');   // 架体
    b(0, 2, 0, 'flower_pot'); b(1, 2, 0, 'flower_pot');
    b(1, 3, 0, 'oak_leaves[persistent=true]');
  }
};

// 镜子 · 3×1×3 · 石英框 + 玻璃板镜面（四面都接 → 整片镜面，框架转 90° 也不会变成玻璃柱）
FB.mirror = {
  name: '镜子',
  w: 3, d: 1, h: 3,
  pal: ['quartz_block', 'glass_pane'],
  build: function (b) {
    var x;
    for (x = 0; x < 3; x++) b(x, 0, 0, 'quartz_block');           // 底座
    b(0, 1, 0, 'quartz_block'); b(2, 1, 0, 'quartz_block');       // 左右框
    b(1, 1, 0, 'glass_pane[east=true,north=true,south=true,west=true]');  // 镜面
    for (x = 0; x < 3; x++) b(x, 2, 0, 'quartz_block');           // 顶框
  }
};

// 讲台 · 2×1×2 · 深木台座 + 讲桌 + 侧边石英台板
FB.lectern = {
  name: '讲台',
  w: 2, d: 1, h: 2,
  pal: ['dark_oak_planks', 'lectern', 'quartz_slab'],
  build: function (b) {
    b(0, 0, 0, 'dark_oak_planks'); b(1, 0, 0, 'dark_oak_planks');   // 台座
    b(0, 1, 0, 'quartz_slab[type=bottom]');                          // 台板
    b(1, 1, 0, 'lectern[facing=north,has_book=true]');               // 讲桌（正面朝北）
  }
};

// 展柜 · 2×3×3 · 木底柜 + 陶罐 + 石英背板 + 玻璃前脸 + 石英顶
FB.display_case = {
  name: '展柜',
  w: 2, d: 3, h: 3,
  pal: ['dark_oak_planks', 'decorated_pot', 'quartz_block', 'glass_pane', 'quartz_slab'],
  build: function (b) {
    var x, z;
    for (x = 0; x < 2; x++) for (z = 0; z < 3; z++) b(x, 0, z, 'dark_oak_planks');   // 底柜
    for (x = 0; x < 2; x++) b(x, 1, 0, 'glass_pane[east=true,north=true,south=true,west=true]');  // 前玻璃
    for (x = 0; x < 2; x++) b(x, 1, 1, 'decorated_pot');                              // 展品
    for (x = 0; x < 2; x++) b(x, 1, 2, 'quartz_block');                               // 背板
    for (x = 0; x < 2; x++) for (z = 0; z < 3; z++) b(x, 2, z, 'quartz_slab[type=bottom]'); // 顶
  }
};

// 钟表架 · 3×1×4 · 深木座 + 石英表盘 + 金指针心 + 木顶檐（呼应钟盘主题）
FB.clock_stand = {
  name: '钟表架',
  w: 3, d: 1, h: 4,
  pal: ['dark_oak_planks', 'quartz_block', 'gold_block', 'oak_slab'],
  build: function (b) {
    var x;
    for (x = 0; x < 3; x++) b(x, 0, 0, 'dark_oak_planks');    // 基座
    for (x = 0; x < 3; x++) b(x, 1, 0, 'quartz_block');       // 表盘下
    b(0, 2, 0, 'quartz_block');
    b(1, 2, 0, 'gold_block');                                 // 指针心
    b(2, 2, 0, 'quartz_block');
    for (x = 0; x < 3; x++) b(x, 3, 0, 'oak_slab[type=bottom]'); // 顶檐
  }
};

// 地图架 · 2×1×2 · 书架当图册柜 + 制图台 + 石英台板
FB.map_stand = {
  name: '地图架',
  w: 2, d: 1, h: 2,
  pal: ['bookshelf', 'cartography_table', 'quartz_slab'],
  build: function (b) {
    b(0, 0, 0, 'bookshelf'); b(1, 0, 0, 'bookshelf');          // 图册柜
    b(0, 1, 0, 'cartography_table');                            // 制图台
    b(1, 1, 0, 'quartz_slab[type=bottom]');
  }
};

// ============================================================================
// 七、结构件
// ============================================================================

// 楼梯扶手 · 1×4×3 · 两段栅栏 + 端柱半砖压顶（可接楼梯边，框架按需旋转/拼接）
FB.railing = {
  name: '楼梯扶手',
  w: 1, d: 4, h: 3,
  pal: ['dark_oak_fence', 'oak_slab'],
  build: function (b) {
    var z;
    for (z = 0; z < 4; z++) b(0, 0, z, 'dark_oak_fence');           // 立柱列
    for (z = 0; z < 4; z++) b(0, 1, z, 'dark_oak_fence');           // 扶手
    b(0, 2, 0, 'oak_slab[type=bottom]');                           // 端柱头
    b(0, 2, 3, 'oak_slab[type=bottom]');
  }
};

// 栏杆柱 · 1×1×3 · 石础 + 木柱 + 石英柱头
FB.baluster = {
  name: '栏杆柱',
  w: 1, d: 1, h: 3,
  pal: ['stone_bricks', 'dark_oak_fence', 'quartz_slab'],
  build: function (b) {
    b(0, 0, 0, 'stone_bricks');        // 础
    b(0, 1, 0, 'dark_oak_fence');      // 柱身
    b(0, 2, 0, 'quartz_slab[type=bottom]'); // 柱头
  }
};

// 门口台阶 · 3×2×1 · 外一阶半砖 + 内一阶石英（门那一侧是高的一阶）
FB.door_step = {
  name: '门口台阶',
  w: 3, d: 2, h: 1,
  pal: ['quartz_slab', 'smooth_quartz'],
  build: function (b) {
    var x;
    for (x = 0; x < 3; x++) b(x, 0, 0, 'quartz_slab[type=bottom]');  // 外阶 0.5
    for (x = 0; x < 3; x++) b(x, 0, 1, 'smooth_quartz');              // 内阶 1.0
  }
};

// 壁龛 · 3×2×3 · 石英背板 + 三面框 + 龛内灯笼
FB.niche = {
  name: '壁龛',
  w: 3, d: 2, h: 3,
  pal: ['quartz_block', 'lantern'],
  build: function (b) {
    var x, y;
    for (x = 0; x < 3; x++) for (y = 0; y < 3; y++) b(x, y, 1, 'quartz_block');   // 背板
    for (x = 0; x < 3; x++) b(x, 0, 0, 'quartz_block');                            // 龛底
    b(0, 1, 0, 'quartz_block'); b(2, 1, 0, 'quartz_block');                        // 左右壁
    b(1, 1, 0, 'lantern[hanging=false]');                                          // 龛灯
    for (x = 0; x < 3; x++) b(x, 2, 0, 'quartz_block');                            // 龛顶
  }
};

// 拱形壁炉 · 3×2×4 · 石砌烟囱背板 + 炉膛 + 倒扣楼梯拱肩 + 营火
FB.fireplace = {
  name: '拱形壁炉',
  w: 3, d: 2, h: 4,
  pal: ['stone_bricks', 'stone_brick_stairs', 'campfire'],
  build: function (b) {
    var x, y;
    for (x = 0; x < 3; x++) for (y = 0; y < 4; y++) b(x, y, 1, 'stone_bricks');   // 烟囱背板
    for (x = 0; x < 3; x++) b(x, 0, 0, 'stone_bricks');                            // 炉台
    b(0, 1, 0, 'stone_bricks'); b(2, 1, 0, 'stone_bricks');                        // 侧柱
    b(0, 2, 0, 'stone_bricks'); b(2, 2, 0, 'stone_bricks');
    b(1, 1, 0, 'campfire[facing=north,lit=true]');                                 // 火
    b(0, 3, 0, 'stone_brick_stairs[facing=east,half=top]');                        // 拱肩（左）
    b(2, 3, 0, 'stone_brick_stairs[facing=west,half=top]');                        // 拱肩（右）
    b(1, 3, 0, 'stone_bricks');                                                    // 拱心
  }
};

// lib/rooms.js —— 按房间职能成套的家具模板
// 用法：R.office({x0,z0,x1,z1}, y, 's')  → 把一整套家具按功能区摆进矩形房间
// 约定：房间内留 1 格贴墙边（家具靠墙），门那一侧留 3 格不放东西
// 依赖：core.js 的 stamp()、furniture.js 的 FB

var R = {};

function inArea(a, x, z, m) {
  m = m == null ? 1 : m;
  return x >= a.x0 + m && x <= a.x1 - m && z >= a.z0 + m && z <= a.z1 - m;
}
function nearAnyDoor(x, z) {
  for (var i = 0; i < OPENS.length; i++) {
    var o = OPENS[i];
    if (o.kind !== 'door') continue;
    if (x >= o.x0 - 3 && x <= o.x1 + 3 && z >= o.z0 - 3 && z <= o.z1 + 3) return true;
  }
  return false;
}
function put(key, a, x, z, y, dir) {
  if (!FB[key]) return;
  if (nearAnyDoor(x, z)) return;        // 门口 3 格内一律不放，避免堵门                 // 库里有没这件家具时静默跳过，别让整栋楼崩
  if (inArea(a, x, z)) stamp(FB[key], x, y, z, dir);
}
function fillRow(key, a, x0, x1, z, y, dir, step) {
  step = step || 2;
  for (var x = x0; x <= x1; x += step) put(key, a, x, z, y, dir);
}

// 通用骨架：地毯 + 四角灯 + 两个盆栽。任何房间先铺这层，再叠职能家具
function base(a, y) {
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('rug', a, cx - 1, cz - 1, y, 'n');
  put('floor_lamp', a, a.x0 + 2, a.z0 + 2, y, 'n');
  put('floor_lamp', a, a.x1 - 2, a.z1 - 2, y, 'n');
  put('plant_tree', a, a.x0 + 2, a.z1 - 2, y, 'n');
  put('plant_small', a, a.x1 - 2, a.z0 + 2, y, 'n');
}

// 起居室：沙发朝门、对面两把椅子、中间茶几
R.living = function (a, y, doorSide) {
  base(a, y);
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('sofa', a, cx - 1, cz - 2, y, 'n');
  put('chair', a, cx - 2, cz + 2, y, 's');
  put('chair', a, cx + 1, cz + 2, y, 's');
  put('tea_table', a, cx - 1, cz, y, 'n');
  put('bookshelf', a, a.x0 + 1, cz - 1, y, 'e');
  put('bookshelf', a, a.x0 + 1, cz + 1, y, 'e');
};

// 餐室：长桌居中、两排椅子、靠墙酒架
R.dining = function (a, y) {
  base(a, y);
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('dining_table', a, cx - 2, cz - 1, y, 'n');
  put('chair', a, cx - 2, cz - 3, y, 's');
  put('chair', a, cx, cz - 3, y, 's');
  put('chair', a, cx - 2, cz + 2, y, 'n');
  put('chair', a, cx, cz + 2, y, 'n');
  put('wine_rack', a, a.x1 - 2, cz - 1, y, 'w');
  put('dish_rack', a, a.x0 + 1, cz, y, 'e');
};

// 书房：书桌靠窗、书架两面墙、阅读角
R.study = function (a, y) {
  base(a, y);
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('desk', a, cx - 1, a.z0 + 1, y, 's');
  put('chair', a, cx, a.z0 + 3, y, 'n');
  put('bookshelf', a, a.x0 + 1, cz - 2, y, 'e');
  put('bookshelf', a, a.x0 + 1, cz, y, 'e');
  put('chair', a, a.x1 - 3, cz + 2, y, 'w');
  put('candlestick', a, cx + 2, a.z0 + 1, y, 'n');
  put('map_stand', a, a.x1 - 3, a.z0 + 2, y, 'w');
};

// 卧房（不能放床，用地铺+屏风代替）
R.bedchamber = function (a, y) {
  base(a, y);
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('floor_bed', a, a.x0 + 2, cz - 1, y, 'e');
  put('screen', a, a.x0 + 5, cz + 1, y, 'n');
  put('wardrobe', a, a.x1 - 2, cz - 1, y, 'w');
  put('cupboard', a, a.x1 - 2, cz + 1, y, 'w');
  put('mirror', a, a.x0 + 2, a.z0 + 1, y, 's');
};

// 议事厅 / 王座厅：王座在一端，两列看台座，中间地毯
R.hall = function (a, y) {
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  put('throne', a, cx - 1, a.z0 + 2, y, 's');
  for (var i = 0; i < 3; i++) {
    put('bleacher', a, a.x0 + 2, cz - 2 + i * 3, y, 'e');
    put('bleacher', a, a.x1 - 5, cz - 2 + i * 3, y, 'w');
  }
  put('rug', a, cx - 1, cz - 1, y, 'n');
  put('statue', a, a.x0 + 2, a.z0 + 2, y, 'n');
  put('statue', a, a.x1 - 4, a.z0 + 2, y, 'n');
  put('chandelier', a, cx - 1, y + 5, cz - 1, 'n');
};

// 库房：箱子堆+货架，中间留叉车道
R.store = function (a, y) {
  for (var x = a.x0 + 2; x <= a.x1 - 3; x += 4) {
    put('chest_pile', a, x, a.z0 + 1, y, 's');
    put('chest_pile', a, x, a.z1 - 2, y, 'n');
  }
  put('wine_rack', a, a.x0 + 1, a.z0 + 4, y, 'n');
  put('smith_stand', a, a.x1 - 3, a.z0 + 4, y, 'n');
};

// 工坊：工作台+铁砧+熔炉+货架
R.workshop = function (a, y) {
  base(a, y);
  put('work_surface', a, a.x0 + 2, a.z0 + 1, y, 's');
  put('smith_stand', a, a.x0 + 2, a.z0 + 4, y, 'n');
  put('furnace_stove', a, a.x1 - 4, a.z1 - 2, y, 'n');
  put('cupboard', a, a.x1 - 2, a.z0 + 1, y, 'w');
  put('chest_pile', a, a.x0 + 1, a.z1 - 3, y, 'n');
};

// 展廊：两侧展柜、中间雕像、尽头钟表架
R.gallery = function (a, y) {
  var cx = Math.floor((a.x0 + a.x1) / 2), cz = Math.floor((a.z0 + a.z1) / 2);
  for (var i = 0; i < 3; i++) {
    put('display_case', a, a.x0 + 2, cz - 3 + i * 3, y, 'e');
    put('display_case', a, a.x1 - 3, cz - 3 + i * 3, y, 'w');
  }
  put('statue', a, cx - 1, cz - 1, y, 'n');
  put('clock_stand', a, cx - 1, a.z0 + 2, y, 's');
  put('lectern', a, a.x0 + 2, a.z0 + 2, y, 'n');
  put('chandelier', a, cx - 1, y + 5, cz - 1, 'n');
};

// 按类型名派发，方便程序里只写字符串
R.byKind = function (kind, a, y, doorSide) {
  var fn = R[kind];
  if (!fn) return false;
  fn(a, y, doorSide);
  return true;
};

// lib/program.js —— 功能室：推导计划（plan）与自检
// 原则：不背固定清单，要求把"语境 → 需求 → 布局"的推导写下来，再核对落地。
// 用法：
//   plan({ climate:'寒带河谷', culture:'中世纪修道院', users:'修士12人', scale:'中型',
//          needs: [{kind:'hall', count:1, why:'迎客与集会'}, ...],
//          place: [{kind:'kitchen', floor:0, zone:'北侧服务区', why:'靠侧门与地窖'}] })
//   declareRoom('宴会厅', 'banquet', box)

var PROG_TYPES = {
  house: { label: '住宅', req: { hall: 1, living: 1, dining: 1, kitchen: 1, toilet: 1, bath: 1, bedroom: 2, study: 1, storage: 1 } },
  castle: { label: '城堡', req: { hall: 1, throne: 1, banquet: 1, kitchen: 1, toilet: 1, bath: 1, bedroom: 2, study: 1, armory: 1, storage: 1, guard: 1 } },
  palace: { label: '宫殿', req: { hall: 1, throne: 1, council: 1, banquet: 1, office: 1, archive: 1, guard: 1, kitchen: 1, storage: 1, bedroom: 2, bath: 1, toilet: 1 } },
  academy: { label: '学院', req: { hall: 1, library: 1, classroom: 1, lab: 1, office: 1, toilet: 1, storage: 1, dorm: 2 } },
  public: { label: '公共建筑', req: { hall: 1, main: 1, locker: 1, shower: 1, toilet_m: 1, toilet_f: 1, storage: 1, plant: 1, lounge: 1 } },
  arcane: { label: '魔法炼金', req: { hall: 1, alchemy: 1, ritual: 1, library: 1, storage: 1, bedroom: 2, study: 1, lab: 1 } },
  workshop: { label: '科技工坊', req: { hall: 1, assembly: 1, research: 1, power: 1, storage: 1, control: 1, dorm: 1 } },
  garden: { label: '赏景亭榭', req: { hall: 1, view: 2, tea: 1 } },
  demo: { label: '库演示', req: { living: 1, study: 1 } }
};

var PROG_MIN = {
  hall: [10, 10], throne: [9, 12], banquet: [10, 10], council: [9, 9],
  living: [7, 7], dining: [7, 7], kitchen: [6, 5], toilet: [3, 4], toilet_m: [3, 4], toilet_f: [3, 4],
  bath: [5, 5], shower: [4, 4], locker: [5, 5], bedroom: [6, 6], study: [5, 5],
  library: [8, 8], classroom: [7, 7], lab: [6, 6], alchemy: [5, 5], ritual: [8, 8],
  armory: [5, 5], storage: [4, 4], guard: [4, 4], office: [5, 5], archive: [5, 5],
  main: [12, 12], plant: [4, 4], lounge: [6, 6], dorm: [5, 5],
  assembly: [8, 8], research: [6, 6], power: [6, 6], control: [5, 5],
  view: [5, 5], tea: [4, 4], chapel: [6, 8], stable: [6, 8], cellar: [5, 5]
};

var PROGRAM = { type: null, plan: null, rooms: [] };

function programType(t) {
  if (!PROG_TYPES[t]) throw new Error('未知建筑类型：' + t);
  PROGRAM.type = t;
  return t;
}

// 推导计划：语境 + 需求（每项带理由）+ 布局（每项带理由）
function plan(p) {
  if (!p || !p.needs || !p.needs.length) throw new Error('plan() 至少要给出 needs（每项带 why）');
  for (var i = 0; i < p.needs.length; i++) {
    if (!p.needs[i].why) throw new Error('needs[' + i + '] (' + p.needs[i].kind + ') 缺少 why —— 写不出理由的房间就是不需要的');
  }
  PROGRAM.plan = p;
  return p;
}

function declareRoom(name, kind, box) {
  var w = Math.abs(box.x1 - box.x0) + 1, d = Math.abs(box.z1 - box.z0) + 1;
  var r = { n: name, kind: kind, w: w, d: d, y: box.y };
  PROGRAM.rooms.push(r);
  return r;
}

function auditProgram() {
  var out = { missing: [], undersized: [], unplanned: [], counts: {}, type: PROGRAM.type, planned: !!PROGRAM.plan };
  for (var i = 0; i < PROGRAM.rooms.length; i++) {
    var r = PROGRAM.rooms[i];
    out.counts[r.kind] = (out.counts[r.kind] || 0) + 1;
    var m = PROG_MIN[r.kind];
    if (m && Math.min(r.w, r.d) < Math.min(m[0], m[1])) {
      out.undersized.push(r.n + '(' + r.kind + ') ' + r.w + '×' + r.d + ' 小于 ' + m[0] + '×' + m[1]);
    }
  }

  if (PROGRAM.plan) {
    var need = {};
    for (var k = 0; k < PROGRAM.plan.needs.length; k++) {
      var nd = PROGRAM.plan.needs[k];
      need[nd.kind] = (need[nd.kind] || 0) + nd.count;
      if ((out.counts[nd.kind] || 0) < need[nd.kind]) {
        out.missing.push(nd.kind + '：计划 ' + need[nd.kind] + '，实有 ' + (out.counts[nd.kind] || 0) + '（理由：' + nd.why + '）');
      }
    }
    for (var kk in out.counts) {
      if (!need[kk]) out.unplanned.push(kk + '×' + out.counts[kk] + '（没有出现在 needs 里，等于没有理由支撑）');
    }
  } else if (PROGRAM.type && PROG_TYPES[PROGRAM.type]) {
    out.fallback = true;
    var req = PROG_TYPES[PROGRAM.type].req;
    for (var t in req) {
      if ((out.counts[t] || 0) < req[t]) out.missing.push(t + ' 需 ' + req[t] + '，实有 ' + (out.counts[t] || 0));
    }
  } else {
    out.missing.push('既没有 plan()，也没有 programType()');
  }
  return out;
}

// lib/furniture-meta.js —— 家具的"用途 / 适用情境"元数据
// 目的：让后续 AI 知道每件预制件为什么存在、什么时候该用，
//       而不是把 42 件家具当随机装饰撒；也允许按需新建家具，但必须补一条元数据。

var FB_META = {
  chair:        { use: '单人坐具', when: '书桌/餐桌/工作台旁，成对出现' },
  sofa:         { use: '双人坐具', when: '起居室面对茶几与壁炉，靠墙放' },
  bench:        { use: '长凳', when: '玄关换鞋、庭院、宴会侧席' },
  throne:       { use: '主座椅', when: '王座厅/议事厅正位，正对大门，抬高 1 格' },
  bleacher:     { use: '看台座', when: '王座厅两侧、竞技场、讲坛' },
  dining_table: { use: '共餐桌', when: '餐厅正中，椅在长边两侧' },
  desk:         { use: '工作/书写台', when: '书房靠窗、办公靠墙' },
  tea_table:    { use: '矮几', when: '沙发前 1 格，配地毯' },
  bar_counter:  { use: '吧台', when: '厨房与餐厅之间、酒窖' },
  work_surface: { use: '操作台', when: '工坊、厨房备餐区' },
  bookshelf:    { use: '藏书/展示', when: '书房与图书馆沿墙成排，双层更好' },
  wardrobe:     { use: '衣柜', when: '卧室靠门侧墙，不挡床' },
  cupboard:     { use: '储物柜', when: '厨房、储藏、走廊尽头' },
  chest_pile:   { use: '堆叠箱', when: '储藏室、仓库、贸易站' },
  wine_rack:    { use: '酒架', when: '地窖、宴会厅侧墙' },
  smith_stand:  { use: '铁砧工位', when: '军械库、铁匠铺，靠水槽' },
  floor_bed:    { use: '地铺', when: '营房、客房、临时住处（无床方块时替代）' },
  daybed:       { use: '榻', when: '书房/观景房休憩' },
  screen:       { use: '隔断', when: '卧室划分更衣区、门厅挡视线' },
  furnace_stove:{ use: '灶台', when: '厨房与烟道相连处' },
  sink:         { use: '水槽', when: '厨房、浴室、工坊' },
  dish_rack:    { use: '餐具架', when: '餐厅与厨房之间' },
  floor_lamp:   { use: '落地光源', when: '房间四角，补光用' },
  chandelier:   { use: '吊灯', when: '大厅/宴会厅正中，层高 ≥6 格' },
  candlestick:  { use: '小光源', when: '桌面、壁龛、走廊转角' },
  statue:       { use: '雕像座', when: '中庭、门厅对景、轴线终点' },
  fountain:     { use: '水景', when: '中庭中心、庭院交叉口' },
  rug:          { use: '地毯', when: '起居区中心，界定功能范围' },
  plant_small:  { use: '小盆栽', when: '墙角、门侧、窗台' },
  plant_bush:   { use: '灌木盆栽', when: '门厅两侧、庭院边缘' },
  plant_tree:   { use: '观叶树', when: '中庭、大房间角落' },
  plant_stand:  { use: '花架', when: '温室、廊下' },
  mirror:       { use: '镜子', when: '更衣、门厅、浴室' },
  lectern:      { use: '讲台', when: '讲堂、图书馆、仪式厅' },
  display_case: { use: '展柜', when: '展廊、宝库、走廊转折处' },
  clock_stand:  { use: '钟表架', when: '钟楼底层、门厅、书房' },
  map_stand:    { use: '地图架', when: '书房、指挥室、航海主题' },
  railing:      { use: '楼梯扶手', when: '梯段两侧、挑台边缘' },
  baluster:     { use: '栏杆柱', when: '阳台、桥、屋顶女儿墙' },
  door_step:    { use: '门口台阶', when: '门内外高差处（只许往上）' },
  niche:        { use: '壁龛', when: '走廊每 12~16 格的视觉断点' },
  fireplace:    { use: '壁炉', when: '起居室/大厅主墙，正对座位组' }
};

// 按房型给推荐家具（返回 key 列表），供 decorate/room 模板调用
var FB_BY_ROOM = {
  hall: ['statue', 'chandelier', 'bench', 'rug', 'plant_bush'],
  throne: ['throne', 'bleacher', 'statue', 'chandelier', 'rug'],
  banquet: ['dining_table', 'chair', 'chandelier', 'wine_rack', 'rug'],
  council: ['dining_table', 'chair', 'map_stand', 'candlestick'],
  living: ['sofa', 'tea_table', 'rug', 'bookshelf', 'floor_lamp', 'fireplace'],
  dining: ['dining_table', 'chair', 'dish_rack', 'chandelier'],
  kitchen: ['furnace_stove', 'sink', 'work_surface', 'cupboard', 'bar_counter'],
  bedroom: ['floor_bed', 'wardrobe', 'screen', 'rug', 'candlestick', 'mirror'],
  study: ['desk', 'chair', 'bookshelf', 'map_stand', 'floor_lamp'],
  library: ['bookshelf', 'lectern', 'desk', 'chair', 'candlestick'],
  bath: ['sink', 'niche', 'mirror', 'bench', 'plant_small'],
  toilet: ['sink', 'mirror', 'niche'],
  storage: ['chest_pile', 'cupboard', 'barrel_alt', 'candlestick'],
  cellar: ['wine_rack', 'chest_pile', 'candlestick'],
  armory: ['smith_stand', 'chest_pile', 'work_surface', 'cupboard'],
  guard: ['bench', 'chest_pile', 'candlestick', 'armory_alt'],
  workshop: ['work_surface', 'smith_stand', 'cupboard', 'chest_pile'],
  gallery: ['display_case', 'statue', 'rug', 'chandelier', 'niche'],
  view: ['daybed', 'tea_table', 'plant_tree', 'rug'],
  chapel: ['lectern', 'bench', 'statue', 'candlestick', 'chandelier']
};

// 需要新建家具时的登记口：新增后必须补 FB_META，否则第九关的"用途说明"会报缺
function newFurniture(key, def, meta) {
  if (!meta || !meta.use || !meta.when) throw new Error('新家具 ' + key + ' 必须写 use 与 when');
  FB[key] = def;
  FB_META[key] = meta;
  return def;
}

function furnishByRoom(kind) {
  return (FB_BY_ROOM[kind] || []).filter(function (k) { return !!FB[k]; });
}

// lib/decor.js —— 按房间职能做"地面 / 墙面 / 天花"三层装饰
// 依据：reference/decor-by-room.md。调用 decorate(area, y, kind, style) 即可一次做齐。
// 约定：area = {x0,z0,x1,z1}；y 是房间地板所在层；装饰全部落在 y 与 y+h-1 上，不挡通行。

var DECOR_STYLE = {
  stone: { floorA: 'polished_andesite', floorB: 'smooth_stone', wall: 'deepslate_bricks', lamp: 'lantern', beam: 'spruce_planks' },
  wood: { floorA: 'oak_planks', floorB: 'spruce_planks', wall: 'dark_oak_planks', lamp: 'lantern', beam: 'oak_planks' },
  noble: { floorA: 'smooth_quartz', floorB: 'polished_andesite', wall: 'quartz_block', lamp: 'sea_lantern', beam: 'dark_oak_planks' },
  rough: { floorA: 'stone_bricks', floorB: 'cobblestone', wall: 'deepslate_bricks', lamp: 'lantern', beam: 'spruce_planks' }
};

// 房型 → 风格与主色地毯
var DECOR_KIND = {
  hall: { s: 'noble', carpet: 'red_carpet' },
  throne: { s: 'noble', carpet: 'red_carpet' },
  banquet: { s: 'noble', carpet: 'red_carpet' },
  council: { s: 'noble', carpet: 'purple_carpet' },
  living: { s: 'wood', carpet: 'brown_carpet' },
  dining: { s: 'wood', carpet: 'brown_carpet' },
  bedroom: { s: 'wood', carpet: 'blue_carpet' },
  study: { s: 'wood', carpet: 'green_carpet' },
  library: { s: 'wood', carpet: 'green_carpet' },
  kitchen: { s: 'stone', carpet: null },
  bath: { s: 'stone', carpet: null },
  toilet: { s: 'stone', carpet: null },
  storage: { s: 'rough', carpet: null },
  cellar: { s: 'rough', carpet: null },
  armory: { s: 'stone', carpet: null },
  guard: { s: 'stone', carpet: null },
  workshop: { s: 'rough', carpet: null },
  gallery: { s: 'noble', carpet: 'red_carpet' },
  view: { s: 'wood', carpet: 'cyan_carpet' },
  chapel: { s: 'noble', carpet: 'red_carpet' }
};

function decorStyle(kind) {
  var d = DECOR_KIND[kind] || { s: 'stone', carpet: null };
  return { c: DECOR_STYLE[d.s] || DECOR_STYLE.stone, carpet: d.carpet };
}

// 三层装饰：地面勾边 + 中央地毯、墙面壁柱 + 壁灯、天花梁 + 吊灯
function decorate(area, y, kind, opt) {
  opt = opt || {};
  var st = decorStyle(kind), C = st.c;
  var x0 = Math.min(area.x0, area.x1), x1 = Math.max(area.x0, area.x1);
  var z0 = Math.min(area.z0, area.z1), z1 = Math.max(area.z0, area.z1);
  var h = opt.h || 9;

  // 1) 地面：中间浅色 + 沿墙一圈勾边（不覆盖原地板材质时更稳）
  for (var x = x0 + 1; x <= x1 - 1; x++) for (var z = z0 + 1; z <= z1 - 1; z++) {
    var edge = (x === x0 + 1 || x === x1 - 1 || z === z0 + 1 || z === z1 - 1);
    if (edge) set(x, y, z, C.floorB);
  }
  // 2) 中央地毯（只在有地毯需求的房型）
  if (st.carpet && opt.noCarpet !== true) {
    var cx = Math.floor((x0 + x1) / 2), cz = Math.floor((z0 + z1) / 2);
    var rw = Math.min(4, Math.floor((x1 - x0) / 4)), rd = Math.min(3, Math.floor((z1 - z0) / 4));
    for (var xx = cx - rw; xx <= cx + rw; xx++) for (var zz = cz - rd; zz <= cz + rd; zz++) {
      if (xx > x0 && xx < x1 && zz > z0 && zz < z1) set(xx, y, zz, st.carpet);
    }
  }
  // 3) 墙面：每 5 格一根壁柱（凸出 0 格，只换材质），每 7 格一盏壁灯
  for (var wx = x0 + 3; wx <= x1 - 3; wx += 5) {
    set(wx, y + 1, z0, C.wall); set(wx, y + 2, z0, C.wall);
    set(wx, y + 1, z1, C.wall); set(wx, y + 2, z1, C.wall);
  }
  for (var lx = x0 + 4; lx <= x1 - 4; lx += 7) {
    set(lx, y + 3, z0 + 1, C.lamp);
    set(lx, y + 3, z1 - 1, C.lamp);
  }
  // 4) 天花：每 4 格一道梁 + 中心一盏吊灯
  for (var bz = z0 + 2; bz <= z1 - 2; bz += 4) {
    for (var bx = x0 + 1; bx <= x1 - 1; bx++) set(bx, y + h - 2, bz, C.beam);
  }
  var mx = Math.floor((x0 + x1) / 2), mz = Math.floor((z0 + z1) / 2);
  set(mx, y + h - 2, mz, 'chain');
  set(mx, y + h - 3, mz, 'lantern[hanging=true]');
  return { style: C, carpet: st.carpet };
}

// lib/windowfix.js —— 收尾统一处理洞口：先给窗装玻璃，再把所有门重新挖通
// 铁律：玻璃只能填窗，绝不能填门；处理完门必须再清一遍，防止窗的填充波及门洞。

var WINDOW_GLASS = 'glass_pane';

function fixWindows() {
  var nWin = 0, nDoor = 0;
  // 1) 窗：装玻璃
  for (var i = 0; i < OPENS.length; i++) {
    var o = OPENS[i];
    if (o.kind !== 'window') continue;
    for (var y = o.y0; y <= o.y1; y++)
      for (var z = o.z0; z <= o.z1; z++)
        for (var x = o.x0; x <= o.x1; x++)
          set(x, y, z, WINDOW_GLASS);
    nWin++;
  }
  // 2) 门：重新挖通（窗的处理可能覆盖到门洞）
  for (var j = 0; j < OPENS.length; j++) {
    var d = OPENS[j];
    if (d.kind !== 'door') continue;
    for (var y2 = d.y0 + 1; y2 <= d.y0 + 2; y2++)
      for (var z2 = d.z0; z2 <= d.z1; z2++)
        for (var x2 = d.x0; x2 <= d.x1; x2++)
          clear(x2, y2, z2, x2, y2, z2);
    nDoor++;
  }
  return { windows: nWin, doors: nDoor };
}

// circular_arena_src.js —— 铁幕圆环·盲盒大逃杀街区 v2（精准门窗连通与建筑立面精修版）
title('铁幕圆环·盲盒大逃杀街区');

var R_OUTER = 68;
var H1 = 8;              // 1F 墙高（地板 G，天花 G+7，净高 6）
var H2 = 7;              // 2F 墙高（地板 G+7，天花 G+13，净高 5）
var Y2 = G + H1 - 1;     // G + 7
var Y3 = Y2 + H2 - 1;    // G + 13

// ---------- 1. 圆形场地路网与广场地基 ----------
for (var z = -R_OUTER - 2; z <= R_OUTER + 2; z++) {
  for (var x = -R_OUTER - 2; x <= R_OUTER + 2; x++) {
    var r2 = x * x + z * z;
    var inGateApron = (r2 <= 70 * 70) && (Math.abs(x) <= 5 || Math.abs(z) <= 5);
    if (r2 > R_OUTER * R_OUTER && !inGateApron) continue;
    var r = Math.sqrt(r2);

    var ground = 'gray_concrete';
    if (r >= 64) {
      ground = (Math.abs(x) <= 4 || Math.abs(z) <= 4) ? 'black_concrete' : 'deepslate_tiles';
    } else if ((r >= 62 && r < 64) || (r >= 51.5 && r < 53.5)) {
      ground = 'smooth_stone';
    } else if (r >= 56.8 && r <= 58.2 && ((Math.abs(x) + Math.abs(z)) % 6 < 3)) {
      ground = 'white_concrete';
    } else if (r <= 31.5) {
      ground = 'polished_andesite';
      if (Math.abs(x) <= 24 && Math.abs(z) <= 2) ground = 'red_concrete';
      if (Math.abs(x) <= 2 && Math.abs(z) <= 2) ground = 'gold_block';
    } else if (Math.abs(x) <= 4 || Math.abs(z) <= 4) {
      ground = 'black_concrete';
      if ((Math.abs(x) === 0 || Math.abs(z) === 0) && ((Math.abs(x) + Math.abs(z)) % 4 < 2)) {
        ground = 'yellow_concrete';
      }
    } else if (Math.abs(x) <= 6 || Math.abs(z) <= 6) {
      ground = 'smooth_stone';
    } else {
      ground = 'stone_bricks';
    }
    set(x, G, z, ground);
  }
}

// ---------- 2. 外环大逃杀圆形边界单层防线与四大门楼 ----------
for (var z = -R_OUTER; z <= R_OUTER; z++) {
  for (var x = -R_OUTER; x <= R_OUTER; x++) {
    var r = Math.sqrt(x * x + z * z);
    if (r < 66.2 || r > 67.6) continue;
    if (Math.abs(x) <= 4 || Math.abs(z) <= 4) continue;
    set(x, G + 1, z, 'deepslate_bricks');
    set(x, G + 2, z, 'deepslate_bricks');
    set(x, G + 3, z, 'stone_bricks');
    set(x, G + 4, z, 'stone_bricks');
    if ((Math.abs(x) + Math.abs(z)) % 10 === 0) {
      set(x, G + 5, z, 'sea_lantern');
    } else {
      set(x, G + 5, z, 'deepslate_brick_slab[type=bottom]');
    }
  }
}

function buildCardinalGate(axis, sign) {
  var c = sign * 67;
  if (axis === 'z') {
    solid(-5, G + 1, c, -5, G + 6, c, 'deepslate_bricks');
    solid(5, G + 1, c, 5, G + 6, c, 'deepslate_bricks');
    solid(-5, G + 6, c, 5, G + 7, c, 'polished_deepslate');
    solid(-4, G + 8, c, 4, G + 8, c, 'stone_brick_slab[type=bottom]');
    set(-3, G + 6, c, 'sea_lantern'); set(3, G + 6, c, 'sea_lantern'); set(0, G + 7, c, 'sea_lantern');
  } else {
    solid(c, G + 1, -5, c, G + 6, -5, 'deepslate_bricks');
    solid(c, G + 1, 5, c, G + 6, 5, 'deepslate_bricks');
    solid(c, G + 6, -5, c, G + 7, 5, 'polished_deepslate');
    solid(c, G + 8, -4, c, G + 8, 4, 'stone_brick_slab[type=bottom]');
    set(c, G + 6, -3, 'sea_lantern'); set(c, G + 6, 3, 'sea_lantern'); set(c, G + 7, 0, 'sea_lantern');
  }
}
buildCardinalGate('z', -1);
buildCardinalGate('z', 1);
buildCardinalGate('x', -1);
buildCardinalGate('x', 1);

// ---------- 3. 街景：集装箱掩体、路灯与四个广场花坛行道树 ----------
function buildRoadContainer(cx, cz, alongX, color) {
  var blk = color + '_terracotta';
  if (alongX) {
    solid(cx - 2, G + 1, cz - 1, cx + 2, G + 3, cz + 1, blk);
    clear(cx - 2, G + 1, cz, cx + 2, G + 2, cz);
    solid(cx - 2, G + 3, cz - 1, cx + 2, G + 3, cz + 1, 'polished_deepslate_slab[type=bottom]');
  } else {
    solid(cx - 1, G + 1, cz - 2, cx + 1, G + 3, cz + 2, blk);
    clear(cx, G + 1, cz - 2, cx, G + 2, cz + 2);
    solid(cx - 1, G + 3, cz - 2, cx + 1, G + 3, cz + 2, 'polished_deepslate_slab[type=bottom]');
  }
}
buildRoadContainer(57, 0, false, 'orange');
buildRoadContainer(-57, 0, false, 'cyan');
buildRoadContainer(0, 57, true, 'red');
buildRoadContainer(0, -57, true, 'blue');

function streetLamp(x, z) {
  set(x, G + 1, z, 'polished_deepslate_wall');
  set(x, G + 2, z, 'deepslate_brick_wall');
  set(x, G + 3, z, 'deepslate_brick_wall');
  set(x, G + 4, z, 'sea_lantern');
  set(x, G + 5, z, 'polished_deepslate_slab[type=bottom]');
}
for (var a = 0; a < 12; a++) {
  var ang = (a * 30 + 15) * Math.PI / 180;
  streetLamp(Math.round(Math.cos(ang) * 53), Math.round(Math.sin(ang) * 53));
  streetLamp(Math.round(Math.cos(ang) * 26), Math.round(Math.sin(ang) * 26));
}

// 4 处对角街心花坛行道树 (25, 25 等位置，r=35.3，彻底避开大楼与天桥)
function buildPlazaTree(tx, tz) {
  solid(tx - 1, G + 1, tz - 1, tx + 1, G + 1, tz + 1, 'stone_brick_slab[type=bottom]');
  set(tx, G + 1, tz, 'grass_block');
  for (var h = 2; h <= 4; h++) set(tx, G + h, tz, 'oak_log');
  solid(tx - 2, G + 5, tz - 2, tx + 2, G + 6, tz + 2, 'oak_leaves[persistent=true]');
  solid(tx - 1, G + 7, tz - 1, tx + 1, G + 7, tz + 1, 'oak_leaves[persistent=true]');
}
buildPlazaTree(25, 25);
buildPlazaTree(-25, 25);
buildPlazaTree(-25, -25);
buildPlazaTree(25, -25);

// ---------- 4. 中心 8 间盲盒仓库拍卖长廊 ----------
var WAREHOUSES = [
  { idx: 1, x0: -24, x1: -14, side: 'north', owner: '屠夫', stripe: 'red_terracotta' },
  { idx: 2, x0: -12, x1: -2,  side: 'north', owner: '冒险家', stripe: 'green_terracotta' },
  { idx: 3, x0: 2,   x1: 12,  side: 'north', owner: '宠物店老板', stripe: 'yellow_terracotta' },
  { idx: 4, x0: 14,  x1: 24,  side: 'north', owner: '魔术师', stripe: 'purple_terracotta' },
  { idx: 5, x0: -24, x1: -14, side: 'south', owner: '钓鱼佬', stripe: 'cyan_terracotta' },
  { idx: 6, x0: -12, x1: -2,  side: 'south', owner: '炼金师', stripe: 'magenta_terracotta' },
  { idx: 7, x0: 2,   x1: 12,  side: 'south', owner: '铁匠', stripe: 'orange_terracotta' },
  { idx: 8, x0: 14,  x1: 24,  side: 'south', owner: '收藏家', stripe: 'lime_terracotta' }
];

for (var wi = 0; wi < WAREHOUSES.length; wi++) {
  var w = WAREHOUSES[wi];
  var isN = w.side === 'north';
  var zBack = isN ? -14 : 14;
  var zDoor = isN ? -6 : 6;
  var zAisle = isN ? -5 : 5;
  var za = Math.min(zBack, zDoor), zb = Math.max(zBack, zDoor);

  solid(w.x0, G, za, w.x1, G, zb, 'smooth_stone');
  solid(w.x0, G + 1, zBack, w.x1, G + 4, zBack, 'bricks');
  solid(w.x0, G + 1, za, w.x0, G + 4, zb, 'deepslate_bricks');
  solid(w.x1, G + 1, za, w.x1, G + 4, zb, 'deepslate_bricks');
  // 工业警示柱与彩色仓库眉线
  solid(w.x0, G + 1, zDoor, w.x0, G + 4, zDoor, 'polished_deepslate');
  solid(w.x1, G + 1, zDoor, w.x1, G + 4, zDoor, 'polished_deepslate');
  set(w.x0, G + 1, zDoor, 'yellow_concrete');
  set(w.x1, G + 1, zDoor, 'yellow_concrete');
  solid(w.x0 + 1, G + 1, zDoor, w.x1 - 1, G + 4, zDoor, 'iron_block');

  // 屋顶肋条 + 门前雨棚挑檐
  solid(w.x0, G + 5, za, w.x1, G + 5, zb, 'deepslate_tiles');
  solid(w.x0, G + 5, zDoor, w.x1, G + 5, zDoor, w.stripe);
  solid(w.x0, G + 5, zAisle, w.x1, G + 5, zAisle, 'polished_deepslate_slab[type=top]');
  set(w.x0 + 2, G + 4, zAisle, 'lantern[hanging=true]');
  set(w.x1 - 2, G + 4, zAisle, 'lantern[hanging=true]');

  var midX = Math.floor((w.x0 + w.x1) / 2);
  WALK_POINTS.push({ n: w.idx + '号仓前(' + w.owner + ')', x: midX, y: G + 1, z: isN ? -4 : 4 });
}

// ---------- 5. 功能规划 ----------
programType('castle');
plan({
  climate: '现代工业商业街区',
  culture: '仓储盲盒大逃杀竞技场',
  users: '主持人 + 4~10 名参拍玩家',
  scale: '直径137格圆环街区',
  needs: [
    { kind: 'hall', count: 1, why: '西南白诊所大厅作为南广场核心交火点' },
    { kind: 'workshop', count: 2, why: '西南工坊与东北汽修厂提供机床掩体与转点' },
    { kind: 'storage', count: 3, why: '五金货仓与集装箱中转站衔接天桥连廊' },
    { kind: 'dining', count: 1, why: '西北咖啡厅一楼座位区与柜台' },
    { kind: 'living', count: 3, why: '咖啡二楼雅座与公寓中转二层起居交火区' },
    { kind: 'bedroom', count: 2, why: '诊所病房与物流公寓二层宿管间' },
    { kind: 'guard', count: 1, why: '西北治安塔首层值班室控制北路闸口' },
    { kind: 'armory', count: 2, why: '西北治安塔与工坊二层兵器军械库' },
    { kind: 'study', count: 2, why: '治安塔三层瞭望台与五金楼二层办公狙击窗台' }
  ]
});

// ---------- 精准外立面开窗与收边工具 (彻底避开全部门洞 + 全连接玻璃板!) ----------
function buildCleanWindowPanel(x0, z0, x1, z1, yBase, cfg, doorDirs) {
  var paneMat = cfg.glass || 'light_gray_stained_glass_pane';
  var trimSlab = cfg.trimSlab || 'polished_deepslate_slab[type=bottom]';
  var trimTop = cfg.trimTop || 'polished_deepslate_slab[type=top]';
  var pilaster = cfg.pilaster || 'polished_deepslate';
  var wy0 = yBase + 2;
  var wy1 = yBase + 4; // 3 格高通透窗

  // 辅助：只在无门且远离角柱的一段横墙上开窗
  function carveXWall(zWall, hasDoor, faceDir) {
    var mid = Math.floor((x0 + x1) / 2) - 1; // 门占据 mid .. mid+1
    var bays = [];
    if (!hasDoor) {
      // 无门整墙开对称双窗或宽三窗
      var w = x1 - x0 + 1;
      if (w >= 16) {
        bays.push([x0 + 3, x0 + 5], [x1 - 5, x1 - 3]);
      } else {
        bays.push([x0 + 3, x0 + 4], [x1 - 4, x1 - 3]);
      }
    } else {
      // 有门之墙只在门两侧够宽时才加侧窗（绝不挨着门框！）
      if (mid - x0 >= 6) bays.push([x0 + 2, x0 + 3]);
      if (x1 - (mid + 1) >= 6) bays.push([x1 - 3, x1 - 2]);
    }
    var paneState = paneMat + '[east=true,west=true]';
    for (var i = 0; i < bays.length; i++) {
      var a = bays[i][0], b = bays[i][1];
      for (var x = a; x <= b; x++) {
        for (var y = wy0; y <= wy1; y++) set(x, y, zWall, paneState);
        set(x, wy0 - 1, zWall, trimSlab);
        set(x, wy1 + 1, zWall, trimTop);
      }
      OPENS.push({ kind: 'window', x0: a, z0: zWall, x1: b, z1: zWall, y0: wy0, y1: wy1, dir: 'ns' });
    }
  }

  function carveZWall(xWall, hasDoor, faceDir) {
    var mid = Math.floor((z0 + z1) / 2) - 1;
    var bays = [];
    if (!hasDoor) {
      var d = z1 - z0 + 1;
      if (d >= 16) {
        bays.push([z0 + 3, z0 + 5], [z1 - 5, z1 - 3]);
      } else {
        bays.push([z0 + 3, z0 + 4], [z1 - 4, z1 - 3]);
      }
    } else {
      if (mid - z0 >= 6) bays.push([z0 + 2, z0 + 3]);
      if (z1 - (mid + 1) >= 6) bays.push([z1 - 3, z1 - 2]);
    }
    var paneState = paneMat + '[north=true,south=true]';
    for (var i = 0; i < bays.length; i++) {
      var a = bays[i][0], b = bays[i][1];
      for (var z = a; z <= b; z++) {
        for (var y = wy0; y <= wy1; y++) set(xWall, y, z, paneState);
        set(xWall, wy0 - 1, z, trimSlab);
        set(xWall, wy1 + 1, z, trimTop);
      }
      OPENS.push({ kind: 'window', x0: xWall, z0: a, x1: xWall, z1: b, y0: wy0, y1: wy1, dir: 'ew' });
    }
  }

  carveXWall(z0, doorDirs.indexOf('n') >= 0, 'north');
  carveXWall(z1, doorDirs.indexOf('s') >= 0, 'south');
  carveZWall(x0, doorDirs.indexOf('w') >= 0, 'west');
  carveZWall(x1, doorDirs.indexOf('e') >= 0, 'east');

  // 四角竖向建筑壁柱 (Pilasters) + 外墙腰线质感
  for (var py = yBase + 1; py <= yBase + (yBase === G ? H1 : H2) - 2; py++) {
    set(x0, py, z0, pilaster);
    set(x1, py, z0, pilaster);
    set(x0, py, z1, pilaster);
    set(x1, py, z1, pilaster);
  }
}

// 换用同色系门框（不要所有房子都配惨白石英门框）
function styledDoorX(x, z, y0, w, lintel, jamb) {
  clear(x, y0 + 1, z, x + w - 1, y0 + 3, z);
  for (var i = 0; i < w; i++) set(x + i, y0 + 4, z, lintel);
  set(x - 1, y0 + 1, z, jamb); set(x - 1, y0 + 2, z, jamb); set(x - 1, y0 + 3, z, jamb);
  set(x + w, y0 + 1, z, jamb); set(x + w, y0 + 2, z, jamb); set(x + w, y0 + 3, z, jamb);
  OPENS.push({ kind: 'door', x0: x, z0: z, x1: x + w - 1, z1: z, y0: y0, y1: y0 + 3, dir: 'ns' });
}
function styledDoorZ(z, x, y0, w, lintel, jamb) {
  clear(x, y0 + 1, z, x, y0 + 3, z + w - 1);
  for (var i = 0; i < w; i++) set(x, y0 + 4, z + i, lintel);
  set(x, y0 + 1, z - 1, jamb); set(x, y0 + 2, z - 1, jamb); set(x, y0 + 3, z - 1, jamb);
  set(x, y0 + 1, z + w, jamb); set(x, y0 + 2, z + w, jamb); set(x, y0 + 3, z + w, jamb);
  OPENS.push({ kind: 'door', x0: x, z0: z, x1: x, z1: z + w - 1, y0: y0, y1: y0 + 3, dir: 'ew' });
}

function buildSectorBuilding(cfg) {
  var x0 = cfg.x0, z0 = cfg.z0, x1 = cfg.x1, z1 = cfg.z1;
  var midX = Math.floor((x0 + x1) / 2);
  var midZ = Math.floor((z0 + z1) / 2);

  var stDir = (cfg.dIn === 'w' || cfg.dIn === 'e') ? 'e' : 'n';
  var stX = (stDir === 'e') ? (x0 + 3) : (x1 - 5);
  var stZStart = (stDir === 'e') ? (z1 - 4) : (z1 - 3);

  if (stDir === 'n') {
    reserve(cfg.name + '井', stX, G + 1, stZStart - 6, stX + 1, Y2 + 2, stZStart);
  } else {
    reserve(cfg.name + '井', stX, G + 1, stZStart, stX + 6, Y2 + 2, stZStart + 1);
  }

  // 1F：关闭 room() 自带的粗糙窗洞，自己来做零冲突精准门窗！
  var f1 = room(cfg.name + '1F', x0, z0, x1, z1, G, {
    h: H1, dir: cfg.dIn, ext: '', noDoor: true,
    base: cfg.base, body: cfg.body1, cap: cfg.belt || 'polished_deepslate',
    floor: 'polished_andesite', inner: cfg.floor1, ceil: 'smooth_stone'
  });
  declareRoom(cfg.name + '1F', cfg.kind1, f1);
  decorate(f1, G, cfg.kind1, { h: H1 });

  var jamb1 = cfg.pilaster || 'polished_deepslate';
  var dirs1 = cfg.dIn + cfg.dOut;
  for (var di = 0; di < 2; di++) {
    var dSide = di === 0 ? cfg.dIn : cfg.dOut;
    if (dSide === 'n') styledDoorX(midX - 1, z0, G, 2, cfg.stairMat + '[facing=south,half=top]', jamb1);
    if (dSide === 's') styledDoorX(midX - 1, z1, G, 2, cfg.stairMat + '[facing=north,half=top]', jamb1);
    if (dSide === 'w') styledDoorZ(midZ - 1, x0, G, 2, cfg.stairMat + '[facing=east,half=top]', jamb1);
    if (dSide === 'e') styledDoorZ(midZ - 1, x1, G, 2, cfg.stairMat + '[facing=west,half=top]', jamb1);
  }
  buildCleanWindowPanel(x0, z0, x1, z1, G, cfg, dirs1);
  R[cfg.furn1](f1, G + 1);

  // 2F：同样无冲突精美门窗
  var f2 = room(cfg.name + '2F', x0, z0, x1, z1, Y2, {
    h: H2, dir: cfg.bridgeSide, ext: '', noDoor: true,
    base: cfg.belt || 'polished_deepslate', body: cfg.body2, cap: cfg.cornice || 'stone_bricks',
    floor: 'smooth_stone', inner: cfg.floor2, ceil: 'deepslate_tiles'
  });
  declareRoom(cfg.name + '2F', cfg.kind2, f2);
  decorate(f2, Y2, cfg.kind2, { h: H2, noCarpet: true });
  if (cfg.bridgeSide === 'n') styledDoorX(midX - 1, z0, Y2, 2, cfg.stairMat + '[facing=south,half=top]', jamb1);
  if (cfg.bridgeSide === 's') styledDoorX(midX - 1, z1, Y2, 2, cfg.stairMat + '[facing=north,half=top]', jamb1);
  if (cfg.bridgeSide === 'w') styledDoorZ(midZ - 1, x0, Y2, 2, cfg.stairMat + '[facing=east,half=top]', jamb1);
  if (cfg.bridgeSide === 'e') styledDoorZ(midZ - 1, x1, Y2, 2, cfg.stairMat + '[facing=west,half=top]', jamb1);
  buildCleanWindowPanel(x0, z0, x1, z1, Y2, cfg, cfg.bridgeSide);
  R[cfg.furn2](f2, Y2 + 1);

  // 楼梯 + 头顶与落地彻底净空
  if (stDir === 'n') {
    stair(cfg.name + '1F梯', stX, G + 1, stZStart, 'n', 7, { width: 2, mat: 'deepslate_brick_stairs', under: 'deepslate_bricks', rail: false });
    clear(stX - 2, Y2 + 1, stZStart - 8, stX + 3, Y2 + 4, stZStart + 1);
    clear(stX, Y2, stZStart - 6, stX + 1, Y2 + 4, stZStart);
    set(stX, Y2, stZStart - 6, 'deepslate_brick_stairs[facing=north,half=bottom]');
    set(stX + 1, Y2, stZStart - 6, 'deepslate_brick_stairs[facing=north,half=bottom]');
    set(stX, Y2, stZStart - 7, 'smooth_stone');
    set(stX + 1, Y2, stZStart - 7, 'smooth_stone');
  } else {
    stair(cfg.name + '1F梯', stX, G + 1, stZStart, 'e', 7, { width: 2, mat: 'deepslate_brick_stairs', under: 'deepslate_bricks', rail: false });
    clear(stX - 1, Y2 + 1, stZStart - 1, stX + 8, Y2 + 4, stZStart + 2);
    clear(stX, Y2, stZStart, stX + 6, Y2 + 4, stZStart + 1);
    set(stX + 6, Y2, stZStart, 'deepslate_brick_stairs[facing=east,half=bottom]');
    set(stX + 6, Y2, stZStart + 1, 'deepslate_brick_stairs[facing=east,half=bottom]');
    set(stX + 7, Y2, stZStart, 'smooth_stone');
    set(stX + 7, Y2, stZStart + 1, 'smooth_stone');
  }

  // 特色建筑外立面与屋顶细节（雨棚 / 停机坪 / 水塔 / 空调机组 / 3F哨塔）
  if (cfg.cafeAwning) {
    // 东面向内广场红白条纹遮阳雨棚
    for (var az = z0 + 2; az <= z1 - 2; az++) {
      if (Math.abs(az - midZ) <= 1) continue;
      set(x1 + 1, G + 4, az, (az % 2 === 0) ? 'red_wool' : 'white_wool');
    }
  }
  if (cfg.medicalCross) {
    // 南白诊所西/北立面红十字医疗标徽
    set(x0 - 1, Y2 + 3, midZ, 'red_concrete');
    set(x0 - 1, Y2 + 4, midZ, 'red_concrete');
    set(x0 - 1, Y2 + 2, midZ, 'red_concrete');
    set(x0 - 1, Y2 + 3, midZ - 1, 'red_concrete');
    set(x0 - 1, Y2 + 3, midZ + 1, 'red_concrete');
  }

  if (cfg.has3F) {
    reserve(cfg.name + '2F井', x0 + 3, Y2 + 1, z0 + 3, x0 + 8, Y3 + 2, z0 + 4);
    var f3 = room(cfg.name + '3F', x0 + 1, z0 + 1, x1 - 1, z1 - 1, Y3, {
      h: 7, dir: 's', ext: '', noDoor: true,
      base: 'deepslate_bricks', body: 'polished_deepslate', cap: 'stone_bricks',
      floor: 'stone_bricks', inner: 'oak_planks', ceil: 'deepslate_tiles'
    });
    declareRoom(cfg.name + '3F', 'study', f3);
    decorate(f3, Y3, 'study', { h: 7, noCarpet: true });
    var m3x = Math.floor((x0 + 1 + x1 - 1) / 2);
    styledDoorX(m3x - 1, z1 - 1, Y3, 2, 'deepslate_brick_stairs[facing=north,half=top]', 'stone_bricks');
    buildCleanWindowPanel(x0 + 1, z0 + 1, x1 - 1, z1 - 1, Y3, cfg, 's');
    R.study(f3, Y3 + 1);
    stair(cfg.name + '2F梯', x0 + 3, Y2 + 1, z0 + 3, 'e', 6, { width: 2, mat: 'stone_brick_stairs', under: 'stone_bricks', rail: false });
    clear(x0 + 8, Y3 + 1, z0 + 3, x0 + 10, Y3 + 3, z0 + 4);
    clear(x0 + 3, Y3, z0 + 3, x0 + 8, Y3 + 4, z0 + 4);
    set(x0 + 8, Y3, z0 + 3, 'stone_brick_stairs[facing=east,half=bottom]');
    set(x0 + 8, Y3, z0 + 4, 'stone_brick_stairs[facing=east,half=bottom]');
    set(x0 + 9, Y3, z0 + 3, 'oak_planks');
    set(x0 + 9, Y3, z0 + 4, 'oak_planks');
    // 哨塔顶角信标与锯齿女墙
    var top3 = Y3 + 7;
    solid(x0 + 1, top3, z0 + 1, x1 - 1, top3, z0 + 1, 'deepslate_brick_slab[type=bottom]');
    solid(x0 + 1, top3, z1 - 1, x1 - 1, top3, z1 - 1, 'deepslate_brick_slab[type=bottom]');
    set(x0 + 1, top3, z0 + 1, 'sea_lantern'); set(x1 - 1, top3, z0 + 1, 'sea_lantern');
    set(x0 + 1, top3, z1 - 1, 'sea_lantern'); set(x1 - 1, top3, z1 - 1, 'sea_lantern');
    WALK_POINTS.push({ n: cfg.name + '3F瞭望台', x: x0 + 9, y: Y3 + 1, z: z0 + 3 });
  } else {
    var roofY = Y2 + H2;
    solid(x0, roofY, z0, x1, roofY, z0, 'deepslate_brick_slab[type=bottom]');
    solid(x0, roofY, z1, x1, roofY, z1, 'deepslate_brick_slab[type=bottom]');
    solid(x0, roofY, z0, x0, roofY, z1, 'deepslate_brick_slab[type=bottom]');
    solid(x1, roofY, z0, x1, roofY, z1, 'deepslate_brick_slab[type=bottom]');
    set(x0, roofY, z0, 'polished_deepslate'); set(x1, roofY, z0, 'polished_deepslate');
    set(x0, roofY, z1, 'polished_deepslate'); set(x1, roofY, z1, 'polished_deepslate');

    if (cfg.helipad) {
      solid(midX - 3, roofY - 1, midZ - 3, midX + 3, roofY - 1, midZ + 3, 'gray_concrete');
      solid(midX - 1, roofY - 1, midZ - 2, midX - 1, roofY - 1, midZ + 2, 'yellow_concrete');
      solid(midX + 1, roofY - 1, midZ - 2, midX + 1, roofY - 1, midZ + 2, 'yellow_concrete');
      set(midX, roofY - 1, midZ, 'yellow_concrete');
      set(midX - 3, roofY, midZ - 3, 'sea_lantern'); set(midX + 3, roofY, midZ + 3, 'sea_lantern');
    } else if (cfg.waterTower) {
      // 屋顶钢架水塔
      var wx = midX - 2, wz = midZ - 2;
      for (var dx = 0; dx <= 2; dx += 2) for (var dz = 0; dz <= 2; dz += 2) {
        set(wx + dx, roofY, wz + dz, 'deepslate_brick_wall');
        set(wx + dx, roofY + 1, wz + dz, 'deepslate_brick_wall');
      }
      solid(wx, roofY + 2, wz, wx + 2, roofY + 3, wz + 2, 'spruce_planks');
      solid(wx, roofY + 4, wz, wx + 2, roofY + 4, wz + 2, 'polished_deepslate_slab[type=bottom]');
    } else {
      // 屋顶工业空调外机 / 排风箱
      solid(midX - 2, roofY, midZ - 1, midX, roofY + 1, midZ, 'light_gray_concrete');
      set(midX - 2, roofY, midZ - 1, 'iron_bars');
    }
  }

  var wpX = (stDir === 'n') ? stX : (stX + 7);
  var wpZ = (stDir === 'n') ? (stZStart - 7) : stZStart;
  WALK_POINTS.push({ n: cfg.name + '1F', x: x0 + 3, y: G + 1, z: z0 + 4 });
  WALK_POINTS.push({ n: cfg.name + '2F', x: wpX, y: Y2 + 1, z: wpZ });
}

buildSectorBuilding({
  name: '东南五金楼', x0: 29, z0: 8, x1: 45, z1: 21, dIn: 'w', dOut: 'e', bridgeSide: 's',
  base: 'deepslate_bricks', body1: 'bricks', body2: 'stone_bricks',
  pilaster: 'polished_deepslate', belt: 'polished_deepslate', cornice: 'deepslate_bricks',
  stairMat: 'deepslate_brick_stairs', trimSlab: 'polished_deepslate_slab[type=bottom]', trimTop: 'polished_deepslate_slab[type=top]',
  glass: 'light_gray_stained_glass_pane', floor1: 'oak_planks', floor2: 'spruce_planks',
  kind1: 'storage', kind2: 'study', furn1: 'store', furn2: 'study'
});
buildSectorBuilding({
  name: '东南中转站', x0: 8, z0: 29, x1: 21, z1: 45, dIn: 'n', dOut: 's', bridgeSide: 'e',
  base: 'deepslate_bricks', body1: 'cyan_terracotta', body2: 'gray_concrete',
  pilaster: 'polished_deepslate', belt: 'smooth_stone', cornice: 'polished_deepslate',
  stairMat: 'stone_brick_stairs', trimSlab: 'stone_brick_slab[type=bottom]', trimTop: 'stone_brick_slab[type=top]',
  glass: 'cyan_stained_glass_pane', floor1: 'stone_bricks', floor2: 'oak_planks',
  kind1: 'storage', kind2: 'living', furn1: 'store', furn2: 'living'
});

buildSectorBuilding({
  name: '西南工坊楼', x0: -45, z0: 8, x1: -29, z1: 21, dIn: 'e', dOut: 'w', bridgeSide: 's',
  base: 'deepslate_bricks', body1: 'bricks', body2: 'terracotta',
  pilaster: 'deepslate_bricks', belt: 'polished_deepslate', cornice: 'polished_deepslate',
  stairMat: 'deepslate_brick_stairs', trimSlab: 'polished_deepslate_slab[type=bottom]', trimTop: 'polished_deepslate_slab[type=top]',
  glass: 'gray_stained_glass_pane', floor1: 'stone_bricks', floor2: 'spruce_planks',
  kind1: 'workshop', kind2: 'armory', furn1: 'workshop', furn2: 'workshop'
});
buildSectorBuilding({
  name: '西南白诊所', x0: -21, z0: 29, x1: -8, z1: 45, dIn: 'n', dOut: 's', bridgeSide: 'w', helipad: true, medicalCross: true,
  base: 'polished_deepslate', body1: 'white_concrete', body2: 'smooth_quartz',
  pilaster: 'smooth_quartz', belt: 'light_gray_concrete', cornice: 'smooth_quartz',
  stairMat: 'quartz_stairs', trimSlab: 'smooth_quartz_slab[type=bottom]', trimTop: 'smooth_quartz_slab[type=top]',
  glass: 'light_blue_stained_glass_pane', floor1: 'smooth_quartz', floor2: 'oak_planks',
  kind1: 'hall', kind2: 'bedroom', furn1: 'hall', furn2: 'bedchamber'
});

buildSectorBuilding({
  name: '西北咖啡馆', x0: -45, z0: -21, x1: -29, z1: -8, dIn: 'e', dOut: 'w', bridgeSide: 'n', cafeAwning: true,
  base: 'deepslate_bricks', body1: 'bricks', body2: 'white_terracotta',
  pilaster: 'stripped_spruce_log', belt: 'polished_deepslate', cornice: 'deepslate_bricks',
  stairMat: 'spruce_stairs', trimSlab: 'spruce_slab[type=bottom]', trimTop: 'spruce_slab[type=top]',
  glass: 'light_gray_stained_glass_pane', floor1: 'oak_planks', floor2: 'spruce_planks',
  kind1: 'dining', kind2: 'living', furn1: 'dining', furn2: 'living'
});
buildSectorBuilding({
  name: '西北治安塔', x0: -21, z0: -45, x1: -8, z1: -29, dIn: 's', dOut: 'n', bridgeSide: 'w', has3F: true,
  base: 'deepslate_bricks', body1: 'polished_deepslate', body2: 'stone_bricks',
  pilaster: 'deepslate_bricks', belt: 'stone_bricks', cornice: 'polished_deepslate',
  stairMat: 'deepslate_brick_stairs', trimSlab: 'deepslate_brick_slab[type=bottom]', trimTop: 'deepslate_brick_slab[type=top]',
  glass: 'black_stained_glass_pane', floor1: 'polished_andesite', floor2: 'spruce_planks',
  kind1: 'guard', kind2: 'armory', furn1: 'workshop', furn2: 'workshop'
});

buildSectorBuilding({
  name: '东北汽修厂', x0: 29, z0: -21, x1: 45, z1: -8, dIn: 'w', dOut: 'e', bridgeSide: 'n',
  base: 'deepslate_bricks', body1: 'gray_concrete', body2: 'orange_terracotta',
  pilaster: 'polished_deepslate', belt: 'polished_deepslate', cornice: 'deepslate_bricks',
  stairMat: 'deepslate_brick_stairs', trimSlab: 'polished_deepslate_slab[type=bottom]', trimTop: 'polished_deepslate_slab[type=top]',
  glass: 'gray_stained_glass_pane', floor1: 'stone_bricks', floor2: 'spruce_planks',
  kind1: 'workshop', kind2: 'storage', furn1: 'workshop', furn2: 'store'
});
buildSectorBuilding({
  name: '东北公寓楼', x0: 8, z0: -45, x1: 21, z1: -29, dIn: 's', dOut: 'n', bridgeSide: 'e', waterTower: true,
  base: 'deepslate_bricks', body1: 'bricks', body2: 'light_gray_terracotta',
  pilaster: 'stone_bricks', belt: 'polished_deepslate', cornice: 'stone_bricks',
  stairMat: 'stone_brick_stairs', trimSlab: 'stone_brick_slab[type=bottom]', trimTop: 'stone_brick_slab[type=top]',
  glass: 'light_gray_stained_glass_pane', floor1: 'oak_planks', floor2: 'oak_planks',
  kind1: 'living', kind2: 'bedroom', furn1: 'living', furn2: 'bedchamber'
});

// ---------- 6. 四象限 2F L形空中钢构连廊天桥 ----------
function buildQuadrantSkybridge(sx, sz) {
  var xIn0 = sx > 0 ? 36 : -38, xIn1 = sx > 0 ? 37 : -37;
  var zIn0 = sz > 0 ? 36 : -38, zIn1 = sz > 0 ? 37 : -37;
  var xRailL = xIn0 - 1, xRailR = xIn1 + 1;
  var zRailT = zIn0 - 1, zRailB = zIn1 + 1;

  var zArmMin = sz > 0 ? 22 : -38;
  var zArmMax = sz > 0 ? 38 : -22;
  solid(xRailL, Y2, zArmMin, xRailR, Y2, zArmMax, 'polished_deepslate');
  clear(xRailL, Y2 + 1, zArmMin, xRailR, Y2 + 3, zArmMax);
  solid(xRailL, Y2 + 1, zArmMin, xRailL, Y2 + 1, zArmMax, 'iron_bars');
  solid(xRailR, Y2 + 1, zArmMin, xRailR, Y2 + 1, zArmMax, 'iron_bars');
  clear(xIn0, Y2 + 1, zArmMin, xIn1, Y2 + 3, zArmMax);

  var xArmMin = sx > 0 ? 22 : -38;
  var xArmMax = sx > 0 ? 38 : -22;
  solid(xArmMin, Y2, zRailT, xArmMax, Y2, zRailB, 'polished_deepslate');
  clear(xArmMin, Y2 + 1, zRailT, xArmMax, Y2 + 3, zRailB);
  solid(xArmMin, Y2 + 1, zRailT, xArmMax, Y2 + 1, zRailT, 'iron_bars');
  solid(xArmMin, Y2 + 1, zRailB, xArmMax, Y2 + 1, zRailB, 'iron_bars');
  clear(xArmMin, Y2 + 1, zIn0, xArmMax, Y2 + 3, zIn1);

  clear(xIn0, Y2 + 1, zIn0, xIn1, Y2 + 3, zIn1);
  if (sx > 0) clear(xRailL, Y2 + 1, zIn0, xRailL, Y2 + 3, zIn1); else clear(xRailR, Y2 + 1, zIn0, xRailR, Y2 + 3, zIn1);
  if (sz > 0) clear(xIn0, Y2 + 1, zRailT, xIn1, Y2 + 3, zRailT); else clear(xIn0, Y2 + 1, zRailB, xIn1, Y2 + 3, zRailB);
}
buildQuadrantSkybridge(1, 1);
buildQuadrantSkybridge(-1, 1);
buildQuadrantSkybridge(-1, -1);
buildQuadrantSkybridge(1, -1);

// ---------- 7. 走查起点 ----------
WALK_START = { x: 0, y: G + 1, z: -60 };
WALK_POINTS.push({ n: '南大门通道', x: 0, y: G + 1, z: 60 });
WALK_POINTS.push({ n: '东大门通道', x: 60, y: G + 1, z: 0 });
WALK_POINTS.push({ n: '西大门通道', x: -60, y: G + 1, z: 0 });
WALK_POINTS.push({ n: '中心拍卖广场', x: 0, y: G + 1, z: 0 });

note('铁幕圆环大逃杀街区 v2：彻底修正门窗避让与全连接彩玻，新增同色系建筑壁柱/腰线、咖啡馆遮阳棚、诊所红十字、公寓水塔与广场绿树');
