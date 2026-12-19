import fs from 'fs'
import path from 'path'
import { fileURLToPath } from 'url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const rootDir = path.dirname(fileURLToPath(import.meta.url))

function localClassPreview() {
  return {
    name: 'local-class-preview',
    apply: 'serve',
    configureServer(server) {
      server.middlewares.use('/__local/class1-board.json', (req, res) => {
        const file = path.join(rootDir, '.local/class1-board.json')
        if (!fs.existsSync(file)) {
          res.statusCode = 404
          res.end('{}')
          return
        }
        res.setHeader('Content-Type', 'application/json; charset=utf-8')
        fs.createReadStream(file).pipe(res)
      })
    }
  }
}

export default defineConfig({
  plugins: [vue(), localClassPreview()],
  server: {
    port: 5173,
    // 【开发环境代理】把 /api 请求转发到后端 8080，解决跨域
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/pbl-app': {
        target: 'http://127.0.0.1:5014',
        changeOrigin: true
      }
    }
  }
})
