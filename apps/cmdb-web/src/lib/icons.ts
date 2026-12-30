import {
  Box,
  Boxes,
  Database,
  Folder,
  History,
  Laptop,
  type LucideIcon,
  Menu,
  Monitor,
  Network,
  Package,
  Server,
  Settings,
  Shield,
  SlidersHorizontal,
  Tag,
  User,
} from 'lucide-react'

/** 메뉴와 클래스에 쓸 수 있는 아이콘. 이름은 서버의 `icon` 값이다. */
export const ICONS: Record<string, LucideIcon> = {
  box: Box,
  boxes: Boxes,
  database: Database,
  folder: Folder,
  history: History,
  laptop: Laptop,
  menu: Menu,
  monitor: Monitor,
  network: Network,
  package: Package,
  server: Server,
  settings: Settings,
  shield: Shield,
  sliders: SlidersHorizontal,
  tag: Tag,
  user: User,
}

/** 고를 수 있는 아이콘의 이름. */
export const ICON_NAMES = Object.keys(ICONS)
