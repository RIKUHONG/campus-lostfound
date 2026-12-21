import campusCard from '../assets/credential-covers/campus-card.svg'
import identityCard from '../assets/credential-covers/identity-card.svg'
import bankCard from '../assets/credential-covers/bank-card.svg'
import studentCard from '../assets/credential-covers/student-card.svg'
import socialSecurityCard from '../assets/credential-covers/social-security-card.svg'
import workCard from '../assets/credential-covers/work-card.svg'

// 公开接口隐藏证件原图时，展示明确标注的类型示意封面，不把商品图当作实物照片。
const covers = [
  { names: ['校园卡', '一卡通'], image: campusCard },
  { names: ['身份证'], image: identityCard },
  { names: ['银行卡'], image: bankCard },
  { names: ['学生证'], image: studentCard },
  { names: ['社保卡', '社会保障卡'], image: socialSecurityCard },
  { names: ['工作证'], image: workCard }
]

export const getCredentialCover = (categoryName = '') => {
  const leaf = String(categoryName).split(/[\/\- >]+/).filter(Boolean).at(-1) || ''
  return covers.find(cover => cover.names.some(name => leaf.includes(name)))?.image || null
}
