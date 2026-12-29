import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Bản build nằm trong thư mục Hosting có sẵn, mở ở <trang>/quan-tri/.
export default defineConfig({
  base: '/quan-tri/',
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      // Luật đơn, giá, cài đặt dùng chung với web khách. Đặt trước '@' cho dễ đọc, hai bí danh không đè nhau.
      '@shared': fileURLToPath(new URL('../web-shared', import.meta.url)),
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  // web-shared nằm ngoài web-admin nên phải cho phép, nếu không máy chủ dev từ chối đọc
  server: { port: 5178, strictPort: true, fs: { allow: ['.', '../web-shared'] } },
  build: { outDir: '../firebase/hosting/public/quan-tri', emptyOutDir: true, chunkSizeWarningLimit: 700 },
})
