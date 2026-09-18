import { defineStore } from 'pinia'
import { unreadCount as unreadCountApi } from '@/api/message'

export const useMessageStore = defineStore('message', {
  state: () => ({
    unread: 0
  }),
  actions: {
    async refresh() {
      try {
        const res = await unreadCountApi()
        if (res.code === 0 && res.data) {
          this.unread = res.data.count || 0
        }
      } catch (e) {
        // silent — badge just stays at last known value
      }
    },
    decrement(n = 1) {
      this.unread = Math.max(0, this.unread - n)
    },
    reset() {
      this.unread = 0
    }
  }
})
