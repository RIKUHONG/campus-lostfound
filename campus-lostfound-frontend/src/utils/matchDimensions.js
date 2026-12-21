/**
 * 匹配评分四维字典（键与后端 match_record.dimension_scores / reasons 一致）
 * 两处使用：雷达图 indicator 顺序、结果卡依据列表顺序，保证图形与文案维度对齐
 */
export const MATCH_DIMENSIONS = [
  { key: 'category', label: '类别一致性' },
  { key: 'time', label: '时间吻合度' },
  { key: 'location', label: '地点吻合度' },
  { key: 'feature', label: '特征吻合度' }
]

/** 分数区间语义（结果卡总分辅助说明用） */
export const scoreLevel = (score) => {
  if (score >= 85) return { label: '高度吻合', tone: 'hit' }
  if (score >= 70) return { label: '较可能', tone: 'good' }
  if (score >= 50) return { label: '待核实', tone: 'mid' }
  return { label: '可能性低', tone: 'low' }
}
