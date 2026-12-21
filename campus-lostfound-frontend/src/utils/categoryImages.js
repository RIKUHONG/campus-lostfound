import { formatImageUrl } from './url'
import { getCredentialCover } from './credentialCovers'

// 普通物品使用已核对的本地照片；隐藏原图的证件按类型显示保护示意封面。
const FALLBACK_OTHER="/uploads/demo/images/tote.jpg"
const CATEGORY_FALLBACKS=[
  { match: ["笔记本电脑"], url: "/uploads/demo/images/laptop-lenovo.jpg" },
  { match: ["有线耳机"], url: "/uploads/demo/images/earphones-wired.jpg" },
  { match: ["普通水杯"], url: "/uploads/demo/images/mug-white.jpg" },
  { match: ["校园卡", "身份证", "银行卡", "学生证", "社保卡", "工作证", "证件", "卡套"], url: "/uploads/demo/images/card-holder.jpg" },
  { match: ["充电宝"], url: "/uploads/demo/images/powerbank-green.jpg" },
  { match: ["存储卡", "U盘"], url: "/uploads/demo/images/usb-black.jpg" },
  { match: ["充电器", "数据线"], url: "/uploads/demo/images/charger-white.jpg" },
  { match: ["车钥匙"], url: "/uploads/demo/images/bike-key.jpg" },
  { match: ["钥匙串"], url: "/uploads/demo/images/key-bear.webp" },
  { match: ["笔记本", "笔记"], url: "/uploads/demo/images/notebook.jpg" },
  { match: ["保温杯", "水杯"], url: "/uploads/demo/images/mug-green-clean.png" },
  { match: ["耳机"], url: "/uploads/demo/images/earbuds.jpg" },
  { match: ["平板"], url: "/uploads/demo/images/tablet-xiaomi.jpg" },
  { match: ["手机", "电子"], url: "/uploads/demo/images/phone-huawei.png" },
  { match: ["穿戴"], url: "/uploads/demo/images/band-black.jpg" },
  { match: ["钥匙"], url: "/uploads/demo/images/door-key.png" },
  { match: ["教材", "书籍"], url: "/uploads/demo/images/math-book.jpg" },
  { match: ["文件", "资料", "办公"], url: "/uploads/demo/images/document-folder.jpg" },
  { match: ["图书", "书"], url: "/uploads/demo/images/threebody.jpg" },
  { match: ["上衣", "外套", "衣物"], url: "/uploads/demo/images/hoodie-gray.jpg" },
  { match: ["帽", "围巾", "手套"], url: "/uploads/demo/images/cap.jpg" },
  { match: ["水壶"], url: "/uploads/demo/images/bottle-sport.jpg" },
  { match: ["手表", "首饰"], url: "/uploads/demo/images/watch.png" },
  { match: ["手链", "项链"], url: "/uploads/demo/images/necklace-gold.webp" },
  { match: ["戒指"], url: "/uploads/demo/images/ring.jpg" },
  { match: ["耳饰"], url: "/uploads/demo/images/earrings.jpg" },
  { match: ["球拍"], url: "/uploads/demo/images/racket.jpg" },
  { match: ["护具"], url: "/uploads/demo/images/knee-support.jpg" },
  { match: ["球", "运动", "器材"], url: "/uploads/demo/images/basketball-clean.jpg" },
  { match: ["眼镜"], url: "/uploads/demo/images/glasses-gold.webp" },
  { match: ["钱包"], url: "/uploads/demo/images/wallet-black.jpg" },
  { match: ["背包", "箱包"], url: "/uploads/demo/images/backpack-navy.jpg" },
  { match: ["文具"], url: "/uploads/demo/images/pen.jpg" },
  { match: ["裤"], url: "/uploads/demo/images/pants-black.jpg" },
  { match: ["鞋"], url: "/uploads/demo/images/shoes-white.jpg" },
  { match: ["伞"], url: "/uploads/demo/images/umbrella-blue.webp" }
]

export const getCategoryFallbackImage=(categoryName)=>{
  const credentialCover = getCredentialCover(categoryName)
  if (credentialCover) return credentialCover
  const text=categoryName || ''
  const leaf=text.split(/[\/\- >]+/).filter(Boolean).at(-1) || text
  const hit=CATEGORY_FALLBACKS.find(entry=>entry.match.some(word=>leaf.includes(word))) || CATEGORY_FALLBACKS.find(entry=>entry.match.some(word=>text.includes(word)))
  return formatImageUrl(hit ? hit.url : FALLBACK_OTHER)
}
