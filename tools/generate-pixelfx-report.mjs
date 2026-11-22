import { readFileSync, writeFileSync } from 'node:fs';
import { allIds, loadEffect } from '../../work/pixelfx-main/tools/lib/fxlib.mjs';

const workspace = new URL('../../', import.meta.url);
const rows = readFileSync(new URL('./pixelfx-audit.tsv', import.meta.url), 'utf8')
  .trim().split(/\r?\n/).map(line => line.split('\t'));
const byId = new Map();
for (const row of rows) {
  const [id, status, location, reason] = row;
  if (!id || !status || !reason || (status === '未用' && location !== '—')) {
    throw new Error('Invalid audit row: ' + row.join('\t'));
  }
  if (byId.has(id)) throw new Error('Duplicate audit id: ' + id);
  byId.set(id, { status, location, reason });
}
const ids = allIds();
const missing = ids.filter((id) => !byId.has(id));
const extra = [...byId.keys()].filter((id) => !ids.includes(id));
if (missing.length || extra.length || ids.length !== 244) {
  throw new Error(JSON.stringify({ total: ids.length, missing, extra }));
}

const counts = Object.fromEntries(['新增', '已有', '未用'].map((status) => [
  status,
  rows.filter((row) => row[1] === status).length,
]));
const output = [
  '# Chambyrinth PixelFX 244 项动画与源码核验',
  '',
  '核验范围是 work/pixelfx-main/src/fx/ 中由原库 allIds() 返回的正式效果。索引文件、分类文件和以下划线开头的实现辅助模块不计为效果。',
  '',
  '逐项对照了渲染帧、绘制代码与游戏事件。“新增”表示本轮核验后接入的效果。“已有”表示核验前已接入的效果。“未用”一栏列出该效果在当前游戏里的取舍理由。',
  '',
  '清单对账结果为 ' + ids.length + ' 项，新增 ' + counts['新增'] + ' 项，已有 ' + counts['已有'] + ' 项，未用 ' + counts['未用'] + ' 项。每项均有具体动画理由与游戏调用位置，或未接入理由。生成器已检查没有重复、遗漏、额外 ID 或空理由。',
  '',
  '所有已接入的效果按组件原始画布分辨率导出透明帧，并用最近邻采样显示。下表为已接入项标注原生单帧宽度和高度。世界空间中的显示比例由枪口、角色或落点决定，HUD 中的连击数、暴击次数和钱包余额由游戏实时提供。',
  '',
];
let category = '';
for (const id of ids) {
  const nextCategory = id.split('/')[0];
  if (nextCategory !== category) {
    category = nextCategory;
    output.push('## ' + category, '', '| ID | 状态 | 游戏位置或动画核验理由 | 帧预览 | 原始源码 |', '|---|---|---|---|---|');
  }
  const { status, location, reason } = byId.get(id);
  const size = status === '未用' ? '' : (await loadEffect(id)).meta.size.join('×') + ' px。';
  const target = location === '—' ? reason : size + location + '。' + reason;
  output.push('| ' + id + ' | ' + status + ' | ' + target + ' | [动画帧](PixelFX预览/' + id + '/contact.png) | [源码](../work/pixelfx-main/src/fx/' + id + '.js) |');
}
output.push('');
writeFileSync(new URL('outputs/Chambyrinth_PixelFX_244项核验.md', workspace), output.join('\n'));
console.log(JSON.stringify({ total: ids.length, counts }, null, 2));
