import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router'
import { pinia } from '../stores'
import { connectSessionBridge } from '../stores/session-store'
import './styles/tokens.css'
import './styles/base.css'

const app = createApp(App)
app.use(pinia)
/* 令牌读取与 401 登出要在首个请求之前接好。 */
connectSessionBridge()
app.use(router)
app.mount('#app')
