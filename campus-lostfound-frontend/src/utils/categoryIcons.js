/**
 * 分类线性图标映射（Element Plus Icons，按大类名称模糊匹配）
 * 大厅分类导航 / 首页分类宫格等处复用，未命中回退通用箱体图标
 */
import {
  Headset, Postcard, Key, Reading, ShoppingBag, Mug, Watch, Basketball, Box
} from '@element-plus/icons-vue'

const ICON_RULES = [
  { match: ['电子'], icon: Headset },
  { match: ['证件', '卡'], icon: Postcard },
  { match: ['钥匙'], icon: Key },
  { match: ['书', '资料'], icon: Reading },
  { match: ['衣', '伞'], icon: ShoppingBag },
  { match: ['杯'], icon: Mug },
  { match: ['首饰', '手表', '饰'], icon: Watch },
  { match: ['运动', '球', '器材'], icon: Basketball }
]

export const getCategoryIcon = (categoryName) => {
  if (categoryName) {
    const hit = ICON_RULES.find((rule) => rule.match.some((word) => categoryName.includes(word)))
    if (hit) return hit.icon
  }
  return Box
}
