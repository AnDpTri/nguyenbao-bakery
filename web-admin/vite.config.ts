import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Bản build nằm trong thư mục Hosting có sẵn, mở ở <trang>/quan-tri/.
export default defineConfig({
  base: '/quan-tri/',
  plugins: [react(), tailwindcss()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: { port: 5178, strictPort: true },
  build: { outDir: '../firebase/hosting/public/quan-tri', emptyOutDir: true, chunkSizeWarningLimit: 700 },
})
