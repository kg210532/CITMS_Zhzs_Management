import request from '@/utils/request'

const BASE = '/citms/recycle'

export function listRecycle(query) {
  return request({ url: BASE + '/list', method: 'get', params: query })
}

export function getRecycle(recycleId) {
  return request({ url: BASE + '/' + recycleId, method: 'get' })
}

export function restoreRecycle(recycleId) {
  return request({ url: BASE + '/restore/' + recycleId, method: 'put' })
}

export function purgeRecycle(recycleId) {
  return request({ url: BASE + '/purge/' + recycleId, method: 'delete' })
}
