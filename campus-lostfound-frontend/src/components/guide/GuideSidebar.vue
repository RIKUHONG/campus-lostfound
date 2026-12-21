<template>
  <aside class="gs-aside">
    <section class="card gs-block">
      <h3 class="gs-block__title">
        <el-icon :size="14"><GuideIcon /></el-icon>
        找回物品四步走
      </h3>
      <ol class="gs-steps">
        <li v-for="(step, index) in STEPS" :key="step.title" class="gs-step">
          <span class="gs-step__no">{{ index + 1 }}</span>
          <div class="gs-step__main">
            <span class="gs-step__title">{{ step.title }}</span>
            <span class="gs-step__desc text-muted">{{ step.desc }}</span>
          </div>
        </li>
      </ol>
    </section>

    <section class="card gs-block">
      <h3 class="gs-block__title">
        <el-icon :size="14"><Search /></el-icon>
        高频问题
      </h3>
      <ul v-if="topQuestions.length" class="gs-top">
        <li v-for="item in topQuestions" :key="item.id">
          <button type="button" class="gs-top__link" @click="$emit('locate', item.id)">
            <span class="gs-top__q">{{ item.question }}</span>
            <el-icon :size="12"><ArrowRight /></el-icon>
          </button>
        </li>
      </ul>
      <p v-else class="text-muted gs-block__foot">指南维护中，可先咨询 寻物智能体</p>
    </section>

    <section class="card gs-block">
      <h3 class="gs-block__title">
        <el-icon :size="14"><OfficeBuilding /></el-icon>
        失物招领处
      </h3>
      <div class="gs-contact">
        <div class="gs-contact__row">
          <span class="text-muted">服务地点</span>
          <span>学生服务中心一层 108 室</span>
        </div>
        <div class="gs-contact__row">
          <span class="text-muted">服务时间</span>
          <span>工作日 08:30 - 17:30</span>
        </div>
        <div class="gs-contact__row">
          <span class="text-muted">证件类核验</span>
          <span>凭学号/工号与本人身份证件</span>
        </div>
      </div>
      <button type="button" class="gs-ask" @click="$emit('ask', null)">
        <el-icon :size="14"><ChatDotRound /></el-icon>
        没找到答案？咨询 寻物智能体
      </button>
    </section>
  </aside>
</template>

<script setup>
import { ArrowRight, ChatDotRound, OfficeBuilding, Search, Guide as GuideIcon } from '@element-plus/icons-vue'

/**
 * 指南页侧栏：找回流程速览 / 高频问题直达 / 招领处联系信息
 * locate 事件 → 主栏展开对应条目并滚动定位；ask 事件 → 携带问题跳 寻物智能体
 */
defineProps({
  topQuestions: { type: Array, default: () => [] }
})

defineEmits(['locate', 'ask'])

const STEPS = [
  { title: '发布或检索信息', desc: '拾获发布招领、丢失发布寻物或检索大厅' },
  { title: 'AI 匹配与推送', desc: '审核通过后自动匹配，命中即推送双方' },
  { title: '提交认领申请', desc: '描述物品独有特征，证件类由招领处核验' },
  { title: '双确认完成归还', desc: '交还与收到双方确认后互相致谢' }
]
</script>

<style scoped>
.gs-aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 12px;
}

.gs-block__title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 12px;
}

.gs-block__title .el-icon {
  color: var(--lf-primary);
}

.gs-block__foot {
  font-size: 12.5px;
}

.gs-steps {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.gs-step {
  position: relative;
  display: flex;
  gap: 10px;
  padding: 7px 0 13px;
}

.gs-step:not(:last-child)::before {
  content: '';
  position: absolute;
  left: 10px;
  top: 30px;
  bottom: -1px;
  width: 1px;
  background: var(--lf-border-light);
}

.gs-step__no {
  width: 21px;
  height: 21px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid rgba(37, 99, 235, 0.35);
  border-radius: 50%;
  font-size: 11.5px;
  color: var(--lf-primary);
  font-variant-numeric: tabular-nums;
}

.gs-step__main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.gs-step__title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
}

.gs-step__desc {
  font-size: 12px;
  line-height: 1.6;
}

.gs-top {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.gs-top li + li {
  border-top: 1px solid var(--lf-border-light);
}

.gs-top__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  border: none;
  background: transparent;
  padding: 9px 2px;
  cursor: pointer;
  text-align: left;
  color: var(--lf-text-secondary);
  transition: color var(--lf-transition);
}

.gs-top__link:hover {
  color: var(--lf-primary);
}

.gs-top__q {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.gs-top__link .el-icon {
  flex-shrink: 0;
  opacity: 0.5;
}

.gs-contact {
  display: flex;
  flex-direction: column;
}

.gs-contact__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  font-size: 12.5px;
}

.gs-contact__row + .gs-contact__row {
  border-top: 1px solid var(--lf-border-light);
}

.gs-contact__row span:first-child {
  flex-shrink: 0;
  font-size: 12px;
}

.gs-contact__row span:last-child {
  color: var(--lf-text-secondary);
  text-align: right;
}

.gs-ask {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  margin-top: 13px;
  padding: 8px 10px;
  border: 1px solid rgba(37, 99, 235, 0.35);
  border-radius: var(--lf-radius);
  background: var(--lf-primary-bg);
  font-size: 13px;
  color: var(--lf-primary);
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.gs-ask:hover {
  background: rgba(37, 99, 235, 0.1);
}

@media (max-width: 992px) {
  .gs-aside {
    position: static;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .gs-block {
    flex: 1 1 240px;
  }
}

@media (max-width: 768px) {
  .gs-aside {
    flex-direction: column;
  }
}
</style>
