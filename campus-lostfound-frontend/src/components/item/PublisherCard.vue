<template>
  <section class="publisher-card">
    <div class="pc-main">
      <el-avatar :size="42" :src="avatarUrl" class="pc-avatar">
        <el-icon><User /></el-icon>
      </el-avatar>
      <div class="pc-info">
        <div class="pc-name-row">
          <span class="pc-name">{{ publisher?.nickname || '平台用户' }}</span>
          <span class="pc-role" :class="{ 'is-staff': isStaffSource }">
            {{ isStaffSource ? '失物招领处' : roleLabel }}
          </span>
        </div>
        <span class="pc-time text-muted">发布于 {{ createTime || '—' }}</span>
      </div>
    </div>

    <div v-if="isStaffSource || depot" class="pc-depot">
      <div class="pc-depot-row">
        <el-icon><OfficeBuilding /></el-icon>
        <span>已交至失物招领处{{ depot?.depotNo ? ` · 台账 ${depot.depotNo}` : '' }}</span>
      </div>
      <div v-if="depot?.storageLocation" class="pc-depot-row is-sub">
        <span>保管位置 {{ depot.storageLocation }}（精确位置到店核验）</span>
      </div>
    </div>

    <p class="pc-contact text-muted">
      {{ isStaffSource
        ? '实物由招领处统一保管，认领请按证件类/普通类流程到店或线上申请。'
        : '为保护双方隐私，线下联系方式已隐藏，认领与归还请通过平台流程完成。' }}
    </p>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { OfficeBuilding, User } from '@element-plus/icons-vue'
import { formatAvatarUrl } from '@/utils/url'

const props = defineProps({
  publisher: { type: Object, default: null }, // { userId, nickname, avatar }
  source: { type: String, default: 'user' }, // user-用户发布 / staff-招领处代管
  depot: { type: Object, default: null }, // { depotNo, storageLocation(已脱敏) }
  createTime: { type: String, default: '' },
  type: { type: String, default: 'found' } // found-拾获者视角 / lost-失主视角
})

const isStaffSource = computed(() => props.source === 'staff' || !!props.depot)
const roleLabel = computed(() => (props.type === 'found' ? '同学拾获' : '失主'))
const avatarUrl = computed(() => formatAvatarUrl(props.publisher?.avatar))
</script>

<style scoped>
.publisher-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.pc-main {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pc-avatar {
  flex-shrink: 0;
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.pc-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.pc-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.pc-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pc-role {
  flex-shrink: 0;
  font-size: 11.5px;
  line-height: 18px;
  padding: 0 8px;
  border-radius: 999px;
  border: 1px solid var(--lf-border);
  color: var(--lf-text-muted);
}

.pc-role.is-staff {
  border-color: rgba(14, 116, 144, 0.3);
  color: #0e7490;
}

.pc-time {
  font-size: 12px;
}

.pc-depot {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 8px 10px;
  border: 1px dashed rgba(14, 116, 144, 0.32);
  border-radius: var(--lf-radius);
  background: rgba(14, 116, 144, 0.04);
}

.pc-depot-row {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #0e7490;
}

.pc-depot-row .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.pc-depot-row.is-sub {
  padding-left: 20px;
  color: var(--lf-text-muted);
}

.pc-contact {
  font-size: 12px;
  line-height: 1.7;
  margin: 0;
}
</style>
