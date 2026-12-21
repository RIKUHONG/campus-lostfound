/**
 * 看板图表统一主题（品牌蓝系弱化色板，无渐变；状态色仅弱化用于角标）
 * 供 BaseChart 系列图表组件与后续看板（TASK016/017）复用
 */

// 环形/多序列色板：品牌蓝明度阶梯 + 中性灰兜底，末位预留给"其他"
export const BLUE_SCALE = ['#2563eb', '#6e97f0', '#9db8f2', '#c0d0f7', '#8a97ad', '#b3bccb', '#d9dee7']

export const INBOUND_COLOR = '#2563eb'
export const OUTBOUND_COLOR = '#9db8f2'

// 双序列折线（拾获/寻物、调用/成功等主次序列）
export const LINE_PRIMARY = '#2563eb'
export const LINE_SECONDARY = '#9db8f2'

// 堆叠柱语义序列（在库蓝 / 逾期弱化琥珀，状态色弱化使用）
export const STOCK_COLOR = '#6e97f0'
export const OVERDUE_COLOR = '#d9a05b'

export const AXIS_LABEL = { color: 'rgba(31, 35, 41, 0.55)', fontSize: 11 }

export const AXIS_LINE = { lineStyle: { color: 'rgba(31, 35, 41, 0.12)' } }

export const SPLIT_LINE = { lineStyle: { color: 'rgba(31, 35, 41, 0.07)' } }

// tooltip 基础样式：细边框小圆角、无阴影扩散，与全局淡卡片一致
export const TOOLTIP_BASE = {
  confine: true,
  padding: [6, 10],
  textStyle: { fontSize: 12, color: '#1f2329' },
  extraCssText:
    'box-shadow: none; border: 1px solid rgba(31, 35, 41, 0.1); border-radius: 8px; background: #fff;'
}

// 图例：小圆点 + 次要色文字，置顶不占图表空间
export const LEGEND_TOP = {
  top: 0,
  right: 0,
  icon: 'circle',
  itemWidth: 8,
  itemHeight: 8,
  itemGap: 14,
  textStyle: { fontSize: 12, color: 'rgba(31, 35, 41, 0.62)' }
}
