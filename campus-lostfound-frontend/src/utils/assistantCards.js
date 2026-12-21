import { Box, Reading, Search } from '@element-plus/icons-vue'

/**
 * 检索命中卡片类型元数据（SSE card 事件与历史 cards 回放共用）：
 * found → 招领详情 / lost → 寻物详情 / guide → 办事指南（聚焦该条）
 */
export const ASSISTANT_CARD_META = {
  found: { label: '招领', icon: Box, route: (id) => `/found/${id}` },
  lost: { label: '寻物', icon: Search, route: (id) => `/lost/${id}` },
  guide: { label: '指南', icon: Reading, route: (id) => `/guide?focus=${id}` }
}
