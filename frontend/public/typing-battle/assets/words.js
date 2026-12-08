// 文字库：面向三年级及以下学生，按“单个字 → 两字词组 → 低难成语 → 古诗诗句”递进
// 所有文字均优先选用小学低年级常见字词，避免生僻字与过难表达。

export const TEXT_BANK = {
  single: [
    '日', '月', '山', '水', '火', '木', '田', '人', '口', '手',
    '足', '心', '眼', '耳', '头', '风', '雨', '云', '雪', '花',
    '草', '鸟', '鱼', '虫', '牛', '马', '羊', '兔', '书', '学',
    '校', '家', '门', '车', '船', '走', '看', '听', '说', '笑',
    '春', '秋', '天', '地', '大', '小', '多', '少', '明', '亮',
  ],
  two: [
    '大海', '小河', '白云', '青山', '春天', '秋天', '花朵', '小鸟',
    '太阳', '月亮', '星星', '山水', '朋友', '老师', '学校', '家人',
    '读书', '写字', '唱歌', '跑步', '高兴', '勇敢', '美丽', '快乐',
    '下雨', '开门', '回家', '早上', '晚上', '水果', '动物', '森林',
  ],
  idiom: [
    '一心一意', '五颜六色', '井井有条', '先人后己', '自言自语',
    '大大小小', '开开心心', '欢天喜地', '山清水秀', '鸟语花香',
    '四面八方', '百花齐放', '高高兴兴', '和风细雨', '万紫千红',
  ],
  poem: [
    '床前明月光', '举头望明月', '白日依山尽', '黄河入海流',
    '春眠不觉晓', '处处闻啼鸟', '谁知盘中餐', '粒粒皆辛苦',
    '欲穷千里目', '更上一层楼', '小荷才露尖尖角', '早有蜻蜓立上头',
  ],
};

const kindNames = {
  single: '单个字',
  two: '两字词组',
  idiom: '成语词组',
  poem: '古诗诗句',
};

function choose(pool, kind) {
  const value = pool[Math.floor(Math.random() * pool.length)];
  return { w: value, m: kindNames[kind], kind };
}

export function getDifficultyLabel(wave) {
  if (wave <= 2) return kindNames.single;
  if (wave <= 4) return kindNames.two;
  if (wave <= 8) return kindNames.idiom;
  return kindNames.poem;
}

export function pickWord(wave) {
  if (wave <= 2) return choose(TEXT_BANK.single, 'single');
  if (wave <= 4) return choose(TEXT_BANK.two, 'two');
  if (wave <= 8) return choose(TEXT_BANK.idiom, 'idiom');
  return choose(TEXT_BANK.poem, 'poem');
}

export function pickBossWord(wave) {
  if (wave <= 4) return choose(TEXT_BANK.two, 'two');
  if (wave <= 8) return choose(TEXT_BANK.idiom, 'idiom');
  return choose(TEXT_BANK.poem, 'poem');
}

export function isBossWave(wave) {
  return wave > 0 && wave % 5 === 0;
}
