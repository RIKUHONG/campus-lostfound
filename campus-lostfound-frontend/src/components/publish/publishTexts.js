/**
 * 发布中心文案字典（拾获招领 / 寻物启事共用一套组件，仅文案与提交接口不同）
 * 供 PublishPage / PublishForm / 成功弹窗等共用，避免文案散落
 */
export const PUBLISH_TEXTS = {
  found: {
    key: 'found',
    pageTitle: '发布拾获招领',
    pageSub: '捡到物品后发布招领信息，帮助失主尽快找回',
    noun: '招领',
    hallText: '招领大厅',
    otherHallText: '寻物大厅',
    timeNoun: '拾获',
    timeLabel: '拾获时间',
    timePlaceholder: '选择拾获时间',
    timeRequired: '请选择拾获时间',
    locationLabel: '拾获地点',
    submitText: '发布招领',
    resubmitText: '重新提交审核',
    successTitle: '发布成功，已提交审核',
    resubmitSuccessTitle: '已重新提交审核',
    photoHint: '第一张为封面，最多 9 张；照片可触发 AI 识别自动回填物品特征',
    timeKey: 'pickupTime'
  },
  lost: {
    key: 'lost',
    pageTitle: '发布寻物启事',
    pageSub: '丢失物品后发布寻物信息，让拾到的人找到你',
    noun: '寻物',
    hallText: '寻物大厅',
    otherHallText: '招领大厅',
    timeNoun: '丢失',
    timeLabel: '丢失时间',
    timePlaceholder: '选择丢失时间',
    timeRequired: '请选择丢失时间',
    locationLabel: '丢失地点',
    submitText: '发布寻物',
    resubmitText: '重新提交审核',
    successTitle: '发布成功，已提交审核',
    resubmitSuccessTitle: '已重新提交审核',
    photoHint: '最多 9 张；上传物品照片可触发 AI 识别自动回填特征，有图更易被匹配',
    timeKey: 'lostTime'
  }
}

export const publishTexts = (type) => PUBLISH_TEXTS[type] || PUBLISH_TEXTS.found
