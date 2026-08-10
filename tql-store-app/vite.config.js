import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'

export default defineConfig({
  plugins: [uni()],
  server: {
    proxy: {
      '/api': {
        target: 'http://10.10.5.144:8080',
        changeOrigin: true,
        configure(proxy) {
          // The local gateway rejects browser Origin headers; the dev proxy is
          // same-origin from the page's perspective, so do not forward it.
          proxy.on('proxyReq', proxyRequest => proxyRequest.removeHeader('origin'))
        }
      }
    }
  }
})
