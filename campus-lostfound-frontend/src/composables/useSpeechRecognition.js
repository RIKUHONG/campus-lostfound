import { ref, getCurrentInstance, onBeforeUnmount } from 'vue'

/**
 * 语音描述转写（浏览器 Web Speech API，无任何第三方语音服务）
 * zh-CN + interimResults：识别过程中持续产出临时的与最终的转写片段；
 * 状态机 待启动 idle → 录音中 recording →（用户点击结束）识别中 recognizing → 完成 done
 * 不支持的浏览器 supported=false，调用方据此隐藏入口。
 *
 * @param {object} options
 * @param {string}   options.lang            识别语言，默认 zh-CN
 * @param {Function} options.onFinal         (text) 每段最终转写文本（实时追加，一段可能多次回调）
 * @param {Function} options.onInterim       (text) 当前临时转写文本（随说话实时变化）
 */
export function useSpeechRecognition(options = {}) {
  const { lang = 'zh-CN', onFinal, onInterim } = options

  const SpeechRecognitionCtor =
    typeof window !== 'undefined'
      ? window.SpeechRecognition || window.webkitSpeechRecognition
      : null

  const supported = !!SpeechRecognitionCtor
  const status = ref('idle')
  const interimText = ref('')
  const errorMessage = ref('')

  let recognition = null
  let manualStop = false
  let restartCount = 0
  let doneTimer = null
  let startTimer = null
  let starting = false
  let attemptSerial = 0
  let failed = false

  const clearStartTimer = () => {
    clearTimeout(startTimer)
    startTimer = null
  }

  const emitFinal = (text) => {
    const value = String(text || '').trim()
    if (value) {
      onFinal?.(value)
    }
  }

  const handleError = (code) => {
    if (code === 'no-speech' || code === 'aborted') {
      return
    }
    const messages = {
      'not-allowed': '麦克风权限被拒绝，请在浏览器地址栏允许麦克风后重试',
      'service-not-allowed': '浏览器不允许使用语音识别服务，请检查站点权限设置',
      'audio-capture': '未检测到可用的麦克风设备',
      network: '语音识别服务网络异常，请检查网络后重试',
      'startup-timeout': '语音服务启动超时，请重试或手动填写物品描述'
    }
    clearStartTimer()
    clearTimeout(doneTimer)
    failed = true
    errorMessage.value = messages[code] || '语音识别异常，请重试'
    status.value = 'idle'
    interimText.value = ''
    manualStop = true
  }

  const armStartTimer = (instance) => {
    clearStartTimer()
    startTimer = setTimeout(() => {
      if (recognition !== instance || status.value !== 'recording') return
      handleError('startup-timeout')
      try {
        instance.abort()
      } catch {
        /* 服务未启动时 abort 可能失败，界面已恢复为可手填状态 */
      }
    }, 15000)
  }

  const createRecognition = () => {
    const instance = new SpeechRecognitionCtor()
    instance.lang = lang
    instance.continuous = true
    instance.interimResults = true

    instance.onstart = () => {
      if (recognition === instance) clearStartTimer()
    }

    instance.onresult = (event) => {
      if (recognition !== instance) return
      clearStartTimer()
      restartCount = 0
      let interim = ''
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const result = event.results[i]
        const text = result[0]?.transcript || ''
        if (result.isFinal) {
          emitFinal(text)
        } else {
          interim += text
        }
      }
      interimText.value = interim.trim()
      onInterim?.(interimText.value)
    }

    instance.onerror = (event) => handleError(event?.error)

    instance.onend = () => {
      if (recognition !== instance) return
      clearStartTimer()
      if (failed) {
        status.value = 'idle'
        return
      }
      if (manualStop) {
        // 用户主动结束：收尾未转正的临时片段，短暂"识别中"后进入完成
        emitFinal(interimText.value)
        interimText.value = ''
        status.value = 'recognizing'
        doneTimer = setTimeout(() => {
          if (status.value === 'recognizing') {
            status.value = 'done'
          }
        }, 400)
        return
      }
      // 非用户操作导致的断开（静音超时等）：仍在录音意图则自动续听，连续失败 5 次放弃
      if (status.value === 'recording') {
        restartCount++
        if (restartCount > 5) {
          errorMessage.value = '语音连接不稳定，已自动停止，请重新开始'
          status.value = 'idle'
          return
        }
        setTimeout(() => {
          if (status.value === 'recording' && !manualStop) {
            try {
              instance.start()
              armStartTimer(instance)
            } catch {
              /* start 抛 InvalidStateError 时忽略，等待下一次 onend */
            }
          }
        }, 150)
      }
    }
    return instance
  }

  const start = async () => {
    if (!supported) {
      errorMessage.value = '当前浏览器不支持语音识别'
      return
    }
    if (status.value === 'recording' || starting) {
      return
    }
    starting = true
    const attempt = ++attemptSerial
    errorMessage.value = ''
    interimText.value = ''
    manualStop = false
    failed = false
    restartCount = 0
    clearTimeout(doneTimer)
    try {
      let permission
      try {
        if (typeof navigator !== 'undefined' && navigator.permissions?.query) {
          permission = await navigator.permissions.query({ name: 'microphone' })
        }
      } catch {
        /* Firefox 等浏览器可能不支持此权限查询，继续由原生服务处理 */
      }
      if (attempt !== attemptSerial || manualStop) return
      if (permission?.state === 'denied') {
        handleError('not-allowed')
        return
      }
      try {
        recognition = recognition || createRecognition()
        recognition.start()
        status.value = 'recording'
        armStartTimer(recognition)
      } catch {
        // 上一个实例尚未完全停止：重建实例再试一次
        try {
          recognition = createRecognition()
          recognition.start()
          status.value = 'recording'
          armStartTimer(recognition)
        } catch {
          clearStartTimer()
          failed = true
          errorMessage.value = '语音识别启动失败，请重试或手动填写物品描述'
          status.value = 'idle'
        }
      }
    } finally {
      if (attempt === attemptSerial) starting = false
    }
  }

  const stop = () => {
    if (!recognition || status.value !== 'recording') {
      return
    }
    manualStop = true
    try {
      recognition.stop()
    } catch {
      status.value = 'recognizing'
    }
  }

  const reset = () => {
    attemptSerial++
    starting = false
    failed = true
    manualStop = true
    clearStartTimer()
    clearTimeout(doneTimer)
    if (recognition) {
      try {
        recognition.abort()
      } catch {
        /* 忽略 */
      }
      recognition = null
    }
    status.value = 'idle'
    interimText.value = ''
    errorMessage.value = ''
  }

  if (getCurrentInstance()) {
    onBeforeUnmount(reset)
  }

  return { supported, status, interimText, errorMessage, start, stop, reset }
}
