<template>
  <div class="pad-pane">
    <header class="pane-head">
      <div class="pane-head__main">
        <h2 class="pane-head__title">领取地址与联系方式</h2>
        <p class="pane-head__sub text-muted">
          认领审核通过后的「约定归还」环节，领取地址将提供给拾获方，联系电话始终脱敏展示
        </p>
      </div>
      <span class="chip" :class="ready ? 'chip-primary' : ''">
        {{ ready ? '信息已就绪' : '待完善' }}
      </span>
    </header>

    <div v-loading="loading" class="pad-grid">
      <section class="card pad-form">
        <div class="pad-form__head">
          <div class="pad-form__title">
            <el-icon :size="16"><LocationInformation /></el-icon>
            <span>约定归还信息</span>
          </div>
          <span class="text-muted pad-form__hint">仅认领双方可见，不在大厅公开</span>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
          <el-form-item label="领取地址" prop="address">
            <el-input
              v-model="form.address"
              type="textarea"
              :rows="3"
              maxlength="200"
              show-word-limit
              resize="none"
              placeholder="如：桃李宿舍 7 栋 512（工作日 18:00 后均在），证件类请填写可到访的时间段"
            />
          </el-form-item>
          <el-form-item label="联系电话" prop="contactPhone">
            <el-input v-model="form.contactPhone" placeholder="11 位手机号，约定归还时脱敏提供给对方" clearable>
              <template #suffix>
                <span class="pad-mask text-muted">{{ maskedPhone || '未填写' }}</span>
              </template>
            </el-input>
          </el-form-item>
        </el-form>

        <div class="pad-form__foot">
          <span class="text-muted">证件卡类认领仍需到失物招领处凭学号/工号线下核验</span>
          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </div>
      </section>

      <aside class="pad-aside">
        <section class="card pad-preview">
          <h3 class="pad-aside__title">拾获方将看到</h3>
          <div class="pad-preview__row">
            <span class="text-muted">领取地址</span>
            <p>{{ form.address?.trim() || '未填写，将引导双方在认领中心线下协商' }}</p>
          </div>
          <div class="pad-preview__row">
            <span class="text-muted">联系电话</span>
            <p>{{ maskedPhone || '未填写' }}</p>
          </div>
          <div class="pad-preview__row">
            <span class="text-muted">院系/部门</span>
            <p>{{ department || '未填写' }}</p>
          </div>
        </section>

        <section class="card pad-tips">
          <h3 class="pad-aside__title">使用说明</h3>
          <ul class="pad-tips__list">
            <li>认领申请通过后，拾获方在「约定归还」面板查看你的领取地址与脱敏电话，用于协商交还时间地点</li>
            <li>电话仅脱敏展示（如 1381****234），平台不会向任何人公开完整号码</li>
            <li>招领处代管的物品按提示到招领处柜台领取，地址信息仅作备用联系</li>
            <li>信息变更保存后即刻生效，后续认领单使用最新内容</li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { LocationInformation } from '@element-plus/icons-vue'
import { getProfileDetailApi, updateProfileDetailApi } from '@/api/user'

/**
 * 个人中心 - 领取地址与联系方式：user_profile.address / contact_phone 的专注视图
 * 右侧为"对方视角预览"，让用户直观看到脱敏后的呈现效果
 */
const loading = ref(false)
const saving = ref(false)
const formRef = ref()

const form = reactive({ address: '', contactPhone: '' })
const department = ref('')

const rules = {
  contactPhone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入有效的 11 位手机号', trigger: 'blur' }],
  address: [{ min: 5, message: '地址过于简短，请补充楼栋/房间等可定位信息', trigger: 'blur' }]
}

const maskedPhone = computed(() => {
  const phone = form.contactPhone?.trim() || ''
  if (!/^1[3-9]\d{9}$/.test(phone)) return ''
  return phone.slice(0, 4) + '****' + phone.slice(8)
})

const ready = computed(() => !!form.address?.trim() && !!maskedPhone.value)

const load = async () => {
  loading.value = true
  try {
    const res = await getProfileDetailApi()
    if (res.success) {
      form.address = res.data?.profile?.address || ''
      form.contactPhone = res.data?.profile?.contactPhone || ''
      department.value = res.data?.profile?.department || ''
    }
  } finally {
    loading.value = false
  }
}

const save = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const res = await updateProfileDetailApi({
      profile: {
        address: form.address.trim() || null,
        contactPhone: form.contactPhone.trim() || null
      }
    })
    if (res.success) {
      ElMessage.success('领取地址已保存，后续认领单即刻使用')
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.pad-pane {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pane-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pane-head__title {
  font-size: 18px;
  font-weight: 600;
  color: var(--lf-text);
}

.pane-head__sub {
  margin-top: 4px;
  font-size: 12.5px;
  max-width: 560px;
}

.pad-grid {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  gap: 16px;
  align-items: start;
}

.pad-form__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.pad-form__title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
}

.pad-form__title .el-icon {
  color: var(--lf-primary);
}

.pad-form__hint {
  font-size: 12px;
}

.pad-mask {
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.pad-form__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 12px;
}

.pad-aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pad-aside__title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 12px;
}

.pad-preview__row {
  padding: 9px 0;
  border-top: 1px solid var(--lf-border-light);
}

.pad-preview__row:first-of-type {
  border-top: none;
  padding-top: 0;
}

.pad-preview__row span {
  font-size: 12px;
  display: block;
  margin-bottom: 3px;
}

.pad-preview__row p {
  font-size: 13.5px;
  line-height: 1.65;
  color: var(--lf-text-secondary);
  word-break: break-all;
}

.pad-tips__list {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.pad-tips__list li {
  position: relative;
  padding-left: 13px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-muted);
}

.pad-tips__list li::before {
  content: '';
  position: absolute;
  left: 1px;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-primary-light);
  opacity: 0.55;
}

@media (max-width: 768px) {
  .pane-head {
    flex-direction: column;
    align-items: stretch;
  }

  .pad-grid {
    grid-template-columns: 1fr;
  }

  .pad-form__foot {
    flex-direction: column-reverse;
    align-items: stretch;
    text-align: center;
  }

  .pad-form__foot .el-button {
    width: 100%;
  }
}
</style>
