import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { normalizeRole } from '@/utils/role'

// 引入页面组件
const Login = () => import('@/views/auth/Login.vue')
const Register = () => import('@/views/auth/Register.vue')
const UserLayout = () => import('@/layouts/UserLayout.vue')
const StaffLayout = () => import('@/layouts/StaffLayout.vue')
const StaffDashboard = () => import('@/views/staff/Dashboard.vue')
const AdminLayout = () => import('@/layouts/AdminLayout.vue')
const AdminDashboard = () => import('@/views/admin/Dashboard.vue')
const AdminUsers = () => import('@/views/admin/Users.vue')
const AdminDict = () => import('@/views/admin/Dict.vue')
const AdminAudit = () => import('@/views/admin/Audit.vue')
const AdminArbitration = () => import('@/views/admin/Arbitration.vue')
const AdminNotice = () => import('@/views/admin/Notice.vue')

// 运营模块（TASK020）：感谢墙运营 / AI 识别统计
const AdminThanks = () => import('@/views/admin/Thanks.vue')
const AdminRecognition = () => import('@/views/admin/Recognition.vue')

// 发布中心（TASK005）：拾获招领 / 寻物启事共用一套发布组件，仅文案与提交接口不同
const PublishFound = () => import('@/views/user/PublishFound.vue')
const PublishLost = () => import('@/views/user/PublishLost.vue')

// 大厅（TASK007）：招领大厅 / 寻物大厅，公开浏览；详情页路由由 TASK008 完整实现
const FoundHall = () => import('@/views/user/FoundHall.vue')
const LostHall = () => import('@/views/user/LostHall.vue')
const ItemDetail = () => import('@/views/user/ItemDetail.vue')

// 我的匹配（TASK010）：AI 匹配结果纯读库展示
const MyMatch = () => import('@/views/user/MyMatch.vue')

// 认领中心（TASK012）：我发起的时间线 + 我收到的三栏对照审核
const ClaimCenter = () => import('@/views/user/ClaimCenter.vue')

// 感谢墙（TASK013）：双确认归还后的感谢互评时间流，公开浏览
const ThanksWall = () => import('@/views/user/ThanksWall.vue')

// 公告与通知（TASK020）：前台公开列表与富文本详情（下线公告不可见）
const NoticeList = () => import('@/views/user/NoticeList.vue')
const NoticeDetail = () => import('@/views/user/NoticeDetail.vue')

// 门户首页（TASK017）：未登录可浏览的平台入口，聚合接口一次取数
const Portal = () => import('@/views/user/Portal.vue')

// staff 认领审核（TASK012）：招领处三栏对照队列 + 证件核验留痕；留痕台账查询
const StaffClaimAudit = () => import('@/views/staff/ClaimAudit.vue')
const StaffCredential = () => import('@/views/staff/CredentialRecords.vue')

// 实物管理（TASK014）：入库登记 / 三态台账与导出 / 招领处招领信息管理
const StaffInbound = () => import('@/views/staff/Inbound.vue')
const StaffDepot = () => import('@/views/staff/Depot.vue')
const StaffFoundManage = () => import('@/views/staff/FoundManage.vue')
const StaffNotice = () => import('@/views/staff/Notice.vue')

// 消息中心（TASK011）：三角色共用，站内消息分类型浏览
const MessageCenter = () => import('@/views/user/MessageCenter.vue')

// 寻物智能体（TASK018）：独立全屏对话页（fullBleed 去容器限制，无 PageHeader）
const Assistant = () => import('@/views/user/Assistant.vue')

// 个人中心（TASK021）：左侧导航 + 右侧内容双栏，四个子页
const ProfileCenter = () => import('@/views/user/ProfileCenter.vue')
const ProfilePublishPane = () => import('@/components/profile/ProfilePublishPane.vue')
const ProfileThanksPane = () => import('@/components/profile/ProfileThanksPane.vue')
const ProfileAccountPane = () => import('@/components/profile/ProfileAccountPane.vue')
const ProfileAddressPane = () => import('@/components/profile/ProfileAddressPane.vue')

// 办事指南（TASK021）：FAQ 分类公开浏览
const Guide = () => import('@/views/user/Guide.vue')

// 个人资料页三端复用（含头像上传、基本信息与师生身份档案编辑）
const SharedProfile = () => import('@/views/common/Profile.vue')

const Forbidden = () => import('@/views/Forbidden.vue')

const routes = [
  {
    path: '/',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'portal-home',
        component: Portal,
        meta: {
          title: '门户首页',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/login',
    name: 'login',
    component: Login,
    meta: {
      title: '登录',
      requiresAuth: false,
      hideForAuth: true
    }
  },
  {
    path: '/register',
    name: 'register',
    component: Register,
    meta: {
      title: '注册',
      requiresAuth: false,
      hideForAuth: true
    }
  },
  {
    path: '/found',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'found-hall',
        component: FoundHall,
        meta: {
          title: '招领大厅',
          requiresAuth: false
        }
      },
      {
        path: ':id(\\d+)',
        name: 'found-detail',
        component: ItemDetail,
        meta: {
          title: '物品详情',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/lost',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'lost-hall',
        component: LostHall,
        meta: {
          title: '寻物大厅',
          requiresAuth: false
        }
      },
      {
        path: ':id(\\d+)',
        name: 'lost-detail',
        component: ItemDetail,
        meta: {
          title: '物品详情',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/publish',
    name: 'publish',
    component: UserLayout,
    redirect: '/publish/found',
    meta: {
      requiresAuth: true,
      roles: ['user', 'admin']
    },
    children: [
      {
        path: 'found',
        name: 'publish-found',
        component: PublishFound,
        meta: {
          title: '发布拾获招领',
          requiresAuth: true,
          roles: ['user', 'admin']
        }
      },
      {
        path: 'lost',
        name: 'publish-lost',
        component: PublishLost,
        meta: {
          title: '发布寻物启事',
          requiresAuth: true,
          roles: ['user', 'admin']
        }
      },
      {
        // 我的发布并入个人中心（TASK021），旧入口保留跳转兼容
        path: 'mine',
        name: 'publish-mine',
        redirect: '/profile/publish'
      }
    ]
  },
  {
    path: '/match',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'my-match',
        component: MyMatch,
        meta: {
          title: '我的匹配',
          requiresAuth: true,
          roles: ['user', 'admin']
        }
      }
    ]
  },
  {
    path: '/claim',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'claim-center',
        component: ClaimCenter,
        meta: {
          title: '认领中心',
          requiresAuth: true,
          roles: ['user', 'admin']
        }
      }
    ]
  },
  {
    path: '/message',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'message-center',
        component: MessageCenter,
        meta: {
          title: '消息中心',
          requiresAuth: true
        }
      }
    ]
  },
  {
    // 个人中心（TASK021）：我的发布 / 我的感谢 / 资料与密码 / 领取地址
    path: '/profile',
    component: UserLayout,
    redirect: '/profile/publish',
    meta: {
      requiresAuth: true
    },
    children: [
      {
        path: 'publish',
        name: 'profile-publish',
        component: ProfilePublishPane,
        meta: {
          title: '我的发布',
          requiresAuth: true
        }
      },
      {
        path: 'thanks',
        name: 'profile-thanks',
        component: ProfileThanksPane,
        meta: {
          title: '我的感谢',
          requiresAuth: true
        }
      },
      {
        path: 'account',
        name: 'profile-account',
        component: ProfileAccountPane,
        meta: {
          title: '资料与密码',
          requiresAuth: true
        }
      },
      {
        path: 'address',
        name: 'profile-address',
        component: ProfileAddressPane,
        meta: {
          title: '领取地址',
          requiresAuth: true
        }
      }
    ]
  },
  {
    // 办事指南（TASK021）：FAQ 分类公开浏览，寻物智能体卡片可带锚点跳转
    path: '/guide',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'guide',
        component: Guide,
        meta: {
          title: '办事指南',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/thanks-wall',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'thanks-wall',
        component: ThanksWall,
        meta: {
          title: '感谢墙',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/notice',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'notice-list',
        component: NoticeList,
        meta: {
          title: '公告与通知',
          requiresAuth: false
        }
      },
      {
        path: ':id(\\d+)',
        name: 'notice-detail',
        component: NoticeDetail,
        meta: {
          title: '公告详情',
          requiresAuth: false
        }
      }
    ]
  },
  {
    path: '/assistant',
    component: UserLayout,
    children: [
      {
        path: '',
        name: 'assistant',
        component: Assistant,
        meta: {
          title: '寻物智能体',
          requiresAuth: true,
          // 悬浮助手覆盖三端，主对话页对 staff 同步开放（面板"完整对话"入口可达）
          roles: ['user', 'staff', 'admin'],
          fullBleed: true,
          // 主对话页隐藏全局悬浮助手（TASK019）
          hideAssistant: true
        }
      }
    ]
  },
  {
    path: '/staff',
    name: 'staff',
    component: StaffLayout,
    redirect: '/staff/dashboard',
    meta: {
      requiresAuth: true,
      roles: ['staff']
    },
    children: [
      {
        path: 'dashboard',
        name: 'staff-dashboard',
        component: StaffDashboard,
        meta: {
          title: '招领处看板',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'inbound',
        name: 'staff-inbound',
        component: StaffInbound,
        meta: {
          title: '实物入库',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'depot',
        name: 'staff-depot',
        component: StaffDepot,
        meta: {
          title: '物品台账',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'claim-audit',
        name: 'staff-claim-audit',
        component: StaffClaimAudit,
        meta: {
          title: '认领审核',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'credential',
        name: 'staff-credential',
        component: StaffCredential,
        meta: {
          title: '证件核验记录',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'found',
        name: 'staff-found',
        component: StaffFoundManage,
        meta: {
          title: '招领信息管理',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'notice',
        name: 'staff-notice',
        component: StaffNotice,
        meta: {
          title: '招领处通知',
          requiresAuth: true,
          roles: ['staff']
        }
      },
      {
        path: 'profile',
        name: 'staff-profile',
        component: SharedProfile,
        meta: {
          title: '个人资料',
          requiresAuth: true,
          roles: ['staff']
        }
      }
    ]
  },
  {
    path: '/admin',
    name: 'admin',
    component: AdminLayout,
    redirect: '/admin/dashboard',
    meta: {
      requiresAuth: true,
      roles: ['admin']
    },
    children: [
      {
        path: 'dashboard',
        name: 'admin-dashboard',
        component: AdminDashboard,
        meta: {
          title: '管理首页',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'audit',
        name: 'admin-audit',
        component: AdminAudit,
        meta: {
          title: '内容审核',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'arbitration',
        name: 'admin-arbitration',
        component: AdminArbitration,
        meta: {
          title: '认领仲裁',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'users',
        name: 'admin-users',
        component: AdminUsers,
        meta: {
          title: '用户管理',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'notice',
        name: 'admin-notice',
        component: AdminNotice,
        meta: {
          title: '公告管理',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'thanks',
        name: 'admin-thanks',
        component: AdminThanks,
        meta: {
          title: '感谢墙运营',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'recognition',
        name: 'admin-recognition',
        component: AdminRecognition,
        meta: {
          title: 'AI 识别统计',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'dict',
        name: 'admin-dict',
        component: AdminDict,
        meta: {
          title: '字典与参数',
          requiresAuth: true,
          roles: ['admin']
        }
      },
      {
        path: 'profile',
        name: 'admin-profile',
        component: SharedProfile,
        meta: {
          title: '个人资料',
          requiresAuth: true,
          roles: ['admin']
        }
      }
    ]
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: Forbidden,
    meta: {
      title: '无权限访问',
      requiresAuth: false
    }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: {
      title: '页面未找到',
      requiresAuth: false
    }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    } else {
      return { top: 0 }
    }
  }
})

// 路由守卫
router.beforeEach(async (to, from, next) => {
  const userStore = useUserStore()

  // 设置页面标题
  if (to.meta.title) {
    document.title = `${to.meta.title} - 拾光寻物`
  }

  // 检查是否需要认证
  if (to.meta.requiresAuth) {
    if (!userStore.isLoggedIn) {
      // 记录目标页，登录成功后原路跳回（门户拍照寻物 → 发布寻物等链路依赖）
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    // 检查角色权限
    if (to.meta.roles) {
      const userRole = normalizeRole(userStore.user?.role)
      const allowRoles = (to.meta.roles || []).map(normalizeRole)
      if (!allowRoles.includes(userRole)) {
        // 避免 next('/') 导致循环（/ -> /login）或“已登录但跳不出去”
        next('/403')
        return
      }
    }
  }

  // 如果已登录用户访问登录/注册页面，根据角色重定向
  if (to.meta.hideForAuth && userStore.isLoggedIn) {
    const role = normalizeRole(userStore.user?.role)
    if (role === 'admin') {
      next('/admin')
    } else if (role === 'staff') {
      next('/staff')
    } else {
      next('/')
    }
    return
  }

  next()
})

export default router