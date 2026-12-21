const RESUME_KEY = 'lf:photo-seek-resume'
const MAX_AGE_MS = 30 * 60 * 1000

// 原始照片可达 10MB，使用 IndexedDB 保存 File，避免 base64 超出会话存储配额。
// sessionStorage 只保存本标签页的随机恢复键，不会在登录前上传文件或调用模型。
const photoCache = {
  async transaction(action) {
    const db = await new Promise((resolve, reject) => {
      const request = indexedDB.open('lf-photo-seek', 1)
      request.onupgradeneeded = () => request.result.createObjectStore('photos', { keyPath: 'id' })
      request.onsuccess = () => resolve(request.result)
      request.onerror = () => reject(request.error)
    })
    try {
      return await new Promise((resolve, reject) => {
        const transaction = db.transaction('photos', 'readwrite')
        let result
        action(transaction.objectStore('photos'), (value) => { result = value })
        transaction.oncomplete = () => resolve(result)
        transaction.onerror = () => reject(transaction.error)
        transaction.onabort = () => reject(transaction.error || new Error('照片暂存已中断'))
      })
    } finally {
      db.close()
    }
  },
  put(record) {
    return this.transaction((store) => {
      const cursor = store.openCursor()
      cursor.onsuccess = () => {
        const row = cursor.result
        if (!row) return
        if (record.savedAt - row.value.savedAt > MAX_AGE_MS) row.delete()
        row.continue()
      }
      store.put(record)
    })
  },
  take(id) {
    return this.transaction((store, setResult) => {
      const request = store.get(id)
      request.onsuccess = () => setResult(request.result?.file || null)
      store.delete(id)
    })
  }
}

export const clearPhotoSeekResume = async (storage = sessionStorage, cache = photoCache) => {
  const raw = storage.getItem(RESUME_KEY)
  storage.removeItem(RESUME_KEY)
  try {
    const saved = JSON.parse(raw || 'null')
    if (saved?.id) await cache.take(saved.id)
  } catch {
    // 元数据损坏时直接清除；残留的照片在下次暂存时按过期时间回收。
  }
}

export const savePhotoSeekResume = async (file, storage = sessionStorage, now = Date.now(), cache = photoCache) => {
  await clearPhotoSeekResume(storage, cache)
  const id = globalThis.crypto.randomUUID()
  await cache.put({ id, file, savedAt: now })
  try {
    storage.setItem(RESUME_KEY, JSON.stringify({ id, savedAt: now }))
  } catch (error) {
    await cache.take(id)
    throw error
  }
}

export const consumePhotoSeekResume = async (storage = sessionStorage, now = Date.now(), cache = photoCache) => {
  const raw = storage.getItem(RESUME_KEY)
  storage.removeItem(RESUME_KEY)
  try {
    const saved = JSON.parse(raw || 'null')
    if (typeof saved?.id !== 'string' || !saved.id) return null
    const file = await cache.take(saved.id)
    if (!Number.isFinite(saved.savedAt)) return null
    const age = now - saved.savedAt
    return age >= 0 && age <= MAX_AGE_MS ? file : null
  } catch {
    return null
  }
}
