import request from '@/utils/request'

const BASE = '/citms/message'

export function listMessage(query) {
  return request({ url: BASE + '/list', method: 'get', params: query })
}

export function unreadCount() {
  return request({ url: BASE + '/unreadCount', method: 'get' })
}

export function markRead(msgId) {
  return request({ url: BASE + '/read', method: 'post', data: { msgId } })
}

export function markAllRead() {
  return request({ url: BASE + '/readAll', method: 'post' })
}
