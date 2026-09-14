import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import electron from 'vite-plugin-electron/simple'

const projectDirectory = fileURLToPath(new URL('.', import.meta.url))

/** 客户端版本取自 package.json，与 Electron app.getVersion() 同源，用于 X-Client-Version。 */
const clientVersion = (
  JSON.parse(readFileSync(resolve(projectDirectory, 'package.json'), 'utf-8')) as { readonly version: string }
).version

export default defineConfig(({ command, mode }) => {
  const environment = loadEnv(mode, process.cwd(), '')
  if (command === 'build' && environment.VITE_DC_DEV_LOGIN === 'true') {
    throw new Error('生产构建禁止开启 VITE_DC_DEV_LOGIN。')
  }
  return {
    define: {
      __DC_CLIENT_VERSION__: JSON.stringify(clientVersion),
    },
    plugins: [
      vue(),
      electron({
        main: {
          entry: 'src/electron/main.ts',
        },
        preload: {
          input: resolve(projectDirectory, 'src/electron/preload.ts'),
        },
      }),
    ],
    server: {
      host: '127.0.0.1',
      port: 5174,
    },
    build: {
      rollupOptions: {
        output: {
          manualChunks(id: string) {
            if (id.includes('/vue/') || id.includes('/vue-router/') || id.includes('/pinia/')) return 'vue-runtime'
            return undefined
          },
        },
      },
    },
  }
})
