const API_BASE = '/api'

function cookie(name) {
  return document.cookie
    .split('; ')
    .find((item) => item.startsWith(`${name}=`))
    ?.split('=').slice(1).join('=')
}

async function csrfHeader() {
  const token = decodeURIComponent(cookie('XSRF-TOKEN') || '')
  return token ? { 'X-XSRF-TOKEN': token } : {}
}

export async function request(path, options = {}) {
  const headers = new Headers(options.headers || {})
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  if (options.method && !['GET', 'HEAD'].includes(options.method.toUpperCase())) {
    const csrf = await csrfHeader()
    Object.entries(csrf).forEach(([key, value]) => headers.set(key, value))
  }
  const response = await fetch(`${API_BASE}${path}`, {
    credentials: 'include',
    ...options,
    headers,
  })
  if (!response.ok) {
    let message = `请求失败 (${response.status})`
    try {
      const body = await response.json()
      message = body.message || message
    } catch {
      // Keep the HTTP status message.
    }
    const error = new Error(message)
    error.status = response.status
    throw error
  }
  if (response.status === 204) return null
  return response.json()
}

export async function login(username, password) {
  await request('/law/auth/csrf')
  return request('/law/auth/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  })
}

export async function logout() {
  await request('/law/auth/csrf')
  return request('/law/auth/logout', { method: 'POST' })
}

export const getMe = () => request('/law/auth/me')
export const listCases = () => request('/law/cases')
export const getCase = (id) => request(`/law/cases/${id}`)
export const createCase = (payload) => request('/law/cases', {
  method: 'POST',
  body: JSON.stringify(payload),
})
export const updateCase = (id, payload) => request(`/law/cases/${id}`, {
  method: 'PATCH',
  body: JSON.stringify(payload),
})
export const deleteCase = (id) => request(`/law/cases/${id}`, { method: 'DELETE' })
export const getMessages = (id) => request(`/law/cases/${id}/chat`)
export const listMaterials = (id) => request(`/law/cases/${id}/materials`)
export const listDrafts = (id) => request(`/law/cases/${id}/drafts`)

export async function uploadMaterial(caseId, file) {
  const data = new FormData()
  data.append('file', file)
  return request(`/law/cases/${caseId}/materials`, { method: 'POST', body: data })
}

export async function generateDraft(caseId, payload) {
  return request(`/law/cases/${caseId}/drafts`, {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export async function downloadFile(path) {
  const response = await fetch(`${API_BASE}${path}`, { credentials: 'include' })
  if (!response.ok) throw new Error('文件下载失败')
  const blob = await response.blob()
  const disposition = response.headers.get('Content-Disposition') || ''
  const match = disposition.match(/filename\*=UTF-8''([^;]+)|filename="?([^";]+)"?/)
  const fileName = decodeURIComponent(match?.[1] || match?.[2] || 'download')
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = fileName
  anchor.click()
  URL.revokeObjectURL(url)
}

export async function streamChat(caseId, question, onEvent) {
  await request('/law/auth/csrf')
  const csrf = await csrfHeader()
  const response = await fetch(`${API_BASE}/law/cases/${caseId}/chat/stream`, {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...csrf,
    },
    body: JSON.stringify({ question }),
  })
  if (!response.ok) {
    throw new Error(`对话请求失败 (${response.status})`)
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const blocks = buffer.split('\n\n')
    buffer = blocks.pop() || ''
    for (const block of blocks) {
      let eventName = 'message'
      const data = []
      for (const line of block.split('\n')) {
        if (line.startsWith('event:')) eventName = line.slice(6).trim()
        if (line.startsWith('data:')) data.push(line.slice(5).trim())
      }
      if (!data.length) continue
      try {
        onEvent(eventName, JSON.parse(data.join('\n')))
      } catch {
        onEvent(eventName, { data: data.join('\n') })
      }
    }
  }
}
