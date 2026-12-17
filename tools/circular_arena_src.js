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
