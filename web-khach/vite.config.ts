import { createReadStream, existsSync, statSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig, type Connect, type Plugin } from 'vite'

const at = (p: string) => fileURLToPath(new URL(p, import.meta.url))

/** Lúc chạy trên máy: đọc mô hình 3D thẳng từ thư mục gốc, không chép thêm một bản. Bản đưa lên mạng lấy từ kho hình Cloudflare. */
function models(): Plugin {
  const phucVu = (s: { middlewares: Connect.Server }) => {
      s.middlewares.use('/mo-hinh/', (req, res, next) => {
        const name = (req.url ?? '').split('?')[0].replace(/[^a-z0-9_.]/g, '')
        const file = [at('../bo-3d/.tho/mo-hinh/' + name), at('../firebase/hosting/public/models/' + name), at('../app/src/main/assets/models/' + name)].find(f => name.endsWith('.glb') && existsSync(f))
        if (!file) return next()
        res.setHeader('Content-Type', 'model/gltf-binary'); res.setHeader('Content-Length', statSync(file).size)
        createReadStream(file).pipe(res)
      })
  }
  return { name: 'mo-hinh-tren-may', configureServer: phucVu, configurePreviewServer: phucVu }
}

export default defineConfig({
  plugins: [react(), tailwindcss(), models()],
  // bo-3d nằm ngoài thư mục web nên phải chỉ rõ three ở đâu
  resolve: { alias: [
    { find: /^@bo3d\//, replacement: at('../bo-3d') + '/' }, { find: /^@\//, replacement: at('./src') + '/' },
    { find: /^three\/addons\//, replacement: at('./node_modules/three/examples/jsm') + '/' }, { find: /^three$/, replacement: at('./node_modules/three/build/three.module.js') },
  ] },
  server: { port: 5180, strictPort: true, fs: { allow: ['..'] } },
  build: { chunkSizeWarningLimit: 800 },
})
