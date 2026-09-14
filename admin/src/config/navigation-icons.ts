import type { Component } from "vue";
import {
  Bell, Box, ChatDotRound, Coin, Cpu, CreditCard, DataBoard, Document, DocumentChecked,
  Key, List, Lock, MagicStick, Message, Monitor, Odometer, Picture, Present, Promotion,
  Service, Setting, ShoppingCart, Tickets, TrendCharts, UploadFilled, UserFilled, WarningFilled,
} from "@element-plus/icons-vue";
import type { NavigationIconKey } from "./navigation";

export const navigationIconMap: Readonly<Record<NavigationIconKey, Component>> = {
  dashboard: DataBoard,
  warning: WarningFilled,
  user: UserFilled,
  order: ShoppingCart,
  points: Coin,
  gift: Present,
  payment: CreditCard,
  invoice: Tickets,
  request: Service,
  task: List,
  usage: TrendCharts,
  audit: DocumentChecked,
  monitor: Monitor,
  assistant: Promotion,
  avatar: Picture,
  custom: MagicStick,
  skill: Box,
  aiService: Cpu,
  channel: ChatDotRound,
  release: UploadFilled,
  content: Bell,
  login: Key,
  message: Message,
  security: Lock,
  status: Odometer,
  log: Document,
  setting: Setting,
};
