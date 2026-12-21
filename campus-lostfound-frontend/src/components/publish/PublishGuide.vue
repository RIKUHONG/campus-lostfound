<template>
  <div class="publish-guide">
    <div class="pg-title">发布指引</div>

    <!-- 发布流程 -->
    <ol class="pg-steps">
      <li v-for="(step, index) in steps" :key="step.title" class="pg-step">
        <span class="pg-step-index">{{ index + 1 }}</span>
        <div class="pg-step-body">
          <div class="pg-step-title">{{ step.title }}</div>
          <div class="pg-step-desc text-muted">{{ step.desc }}</div>
        </div>
      </li>
    </ol>

    <!-- 审核说明 -->
    <div class="pg-block">
      <div class="pg-block-title">
        <el-icon><Clock /></el-icon>
        审核与展示
      </div>
      <p class="pg-text text-muted">
        提交后信息进入「待审核」状态，平台审核通过后将在{{ hallText }}展示；
        若被驳回，可在「我的发布」中查看原因并修改后重新提交。
      </p>
    </div>

    <!-- 温馨提示 -->
    <div class="pg-block">
      <div class="pg-block-title">
        <el-icon><InfoFilled /></el-icon>
        温馨提示
      </div>
      <ul class="pg-tips">
        <li v-for="tip in tips" :key="tip">{{ tip }}</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Clock, InfoFilled } from '@element-plus/icons-vue'

const props = defineProps({
  type: { type: String, default: 'found' }
})

const isLost = props.type === 'lost'

const hallText = computed(() => (isLost ? '寻物大厅' : '招领大厅'))

const steps = isLost
  ? [
      { title: '上传物品照片', desc: '可上传丢失物品的照片（最多 9 张），有图更易被匹配' },
      { title: 'AI 识别或手动填写', desc: '照片可触发 AI 识别自动回填特征，也可完全手动填写' },
      { title: '补全时间与地点', desc: '丢失时间与地点越准确，智能匹配命中率越高' },
      { title: '提交等待审核', desc: '审核通过后在寻物大厅展示，匹配到招领会站内通知你' }
    ]
  : [
      { title: '上传物品照片', desc: '拍摄拾获物品照片（最多 9 张），首张将作为封面' },
      { title: 'AI 识别或手动填写', desc: '照片可触发 AI 识别自动回填特征，也可完全手动填写' },
      { title: '补全拾获信息', desc: '填写拾获时间与地点，便于失主确认与上门认领' },
      { title: '提交等待审核', desc: '审核通过后在招领大厅展示，失主可直接申请认领' }
    ]

const tips = [
  '证件卡类信息将自动脱敏展示，失主需到失物招领处人工核验认领',
  '拾获/丢失时间最早可回溯 30 天，不能晚于当前时间',
  '描述含违禁词会被拦截，请规范填写物品与经过信息',
  '语音输入基于浏览器 Web Speech API，Chrome / Edge 可用，其他浏览器自动隐藏入口'
]
</script>

<style scoped>
.publish-guide {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 15px 16px 16px;
}

.pg-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 10px;
}

.pg-steps {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.pg-step {
  display: flex;
  gap: 10px;
  padding: 8px 0;
}

.pg-step + .pg-step {
  border-top: 1px solid var(--lf-border-light);
}

.pg-step-index {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 1px solid rgba(37, 99, 235, 0.45);
  color: var(--lf-primary);
  font-size: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 1px;
}

.pg-step-title {
  font-size: 12.5px;
  font-weight: 500;
}

.pg-step-desc {
  font-size: 12px;
  line-height: 1.6;
  margin-top: 2px;
}

.pg-block {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}

.pg-block-title {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--lf-text);
}

.pg-block-title .el-icon {
  font-size: 13px;
  color: rgba(37, 99, 235, 0.6);
}

.pg-text {
  font-size: 12px;
  line-height: 1.7;
  margin-top: 6px;
}

.pg-tips {
  list-style: none;
  margin-top: 6px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pg-tips li {
  font-size: 12px;
  line-height: 1.65;
  color: var(--lf-text-muted);
  padding-left: 11px;
  position: relative;
}

.pg-tips li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: rgba(37, 99, 235, 0.45);
}
</style>
