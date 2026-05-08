# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

中文猜词直播游戏（类似 Semantle/Contexto），基于词向量语义相似度。玩家通过弹幕发送两字词语，系统立即计算与目标词的语义关联度并实时展示。单人猜中即结束，超过 120 次无人猜中自动换题。

## Commands

```bash
# 后端 (必须在 backend 目录下运行，配置文件使用相对路径)
cd backend
mvn spring-boot:run          # 启动开发服务器 (端口 8080)

# 前端
cd frontend
npm install                  # 安装依赖
npm run dev                  # 启动开发服务器 (端口 3000)
npm run build                # 构建生产版本

# 清除数据库
rm backend/data/game.db      # 重启后端会自动创建新数据库
```

## Architecture

### Backend (Spring Boot 3.2, Java 17)

```
backend/src/main/java/com/guessword/
├── config/
│   ├── WebConfig.java             # CORS (allow all)
│   ├── WebSocketConfig.java       # STOMP 端点 /ws/game, SockJS
│   └── CorsFilter.java            # CORS Servlet 过滤器
├── controller/
│   ├── GameController.java        # REST API (/api/submit, /api/room/status, /api/leaderboard, /api/dimensions)
│   └── WebSocketController.java   # WS 连接时推送初始状态
├── service/
│   ├── GameService.java           # 核心游戏逻辑：即时猜测、频次限制、重复词标记、120次上限
│   ├── VectorService.java         # 词向量加载、余弦相似度、10维度评分、随机选目标词
│   ├── PinyinService.java         # 拼音转换、渐进式拼音提示生成
│   └── BarrageClientService.java  # WebSocket 客户端连接 ws://127.0.0.1:8888，自动提交两字中文弹幕
├── model/                         # JPA: Player, GameRecord, GuessRecord
└── repository/                    # Spring Data JPA (SQLite)
```

**核心流程**:
- `GameService.submitWord()` 收到词语后立即计算相似度并广播结果，无轮次概念
- 频次限制：每人每 10 秒最多 3 个词（滑动窗口，`ConcurrentHashMap<String, Deque<Long>>`）
- 重复词标记：`ConcurrentHashMap<String, Integer>` 记录每个词被猜次数，重复词显示"第N次"标签
- 重复词不计入总猜测次数，不参与相似度计算
- 猜中 → 10 秒后新游戏；达到 120 次 → 3 秒后新游戏
- `guessCount` 使用 `AtomicInteger` 保证线程安全
- `BarrageClientService` 从外部弹幕服务器接收消息，过滤 `^[\u4e00-\u9fa5]{2}$` 自动提交
- `PinyinService` 生成渐进式拼音提示：第60轮提示第一个字首字母，第90轮提示第二个字首字母

### Frontend (React 18 + Vite 5)

```
frontend/src/
├── App.jsx                  # 主组件：加载状态、排行榜、上一局结果（LastGameResult、LeaderboardCard 内联）
├── components/
│   ├── LiveDanmaku.jsx      # 实时弹幕队列（昵称左半/词语右半，显示相似度，重复词标记"第N次"）
│   ├── GuessHistory.jsx     # 历史猜测 + 雷达图水印背景 + 进度条 + 接近提示 + 拼音提示
│   └── ThemeSwitcher.jsx    # 主题下拉切换
├── hooks/
│   └── useWebSocket.js      # STOMP + SockJS → /ws/game，处理 word_submitted/guess_result/game_won/new_game/pinyin_hint
└── store/
    ├── gameStore.js         # Zustand: gameId, guessHistory, currentSubmissions, pinyinHint 等
    └── themeStore.js        # 17 种主题（11 种浅色 + 6 种直播专用高对比度）
```

**未使用的组件**（旧系统遗留）: `Leaderboard.jsx`, `RadarChart.jsx`, `RoundResultCard.jsx`

**Vite 关键配置**:
- `define: { global: 'globalThis' }` — sockjs-client 兼容性必需
- 代理 `/api` 和 `/ws` 到后端 8080

## API

| 端点 | 方法 | 功能 |
|------|------|------|
| `GET /api/room/status` | GET | 获取游戏状态 (含 debugAnswer/目标词、pinyinHint) |
| `POST /api/submit` | POST | `{nickname, word}` → 立即返回得分 |
| `GET /api/leaderboard` | GET | 排行榜 (按胜场排序) |
| `POST /api/dimensions` | POST | `{word}` → `{dimensions, guessScores, targetScores}` (空 word 返回目标词维度) |

## WebSocket Events (STOMP /topic/game)

| 事件类型 | 内容 |
|---------|------|
| `word_submitted` | `{word, player, duplicate, wordCount}` — 实时弹幕 |
| `guess_result` | `{guessNumber, word, score, correct, inVocab, player}` |
| `pinyin_hint` | `{displayPinyins, revealed, active, pinyinCount}` — 渐进式拼音提示 |
| `game_won` | `{gameId, winner, word}` — winner 可为 null (120次耗尽) |
| `new_game` | `{gameId}` |

## Key Design Decisions

- **相似度**: 余弦相似度 `max(0, dot)` (向量已预归一化)，范围 0~1
- **目标词**: 从 `common_words.txt` 随机选取，需在词向量中存在
- **10 语义维度**: 食物/学习/游戏/科技/艺术/自然/情感/运动/动物/生活，每维度 6 个锚点词取均值
- **雷达图**: 仅显示目标词画像（数值×2），作为历史猜测区域的背景水印
- **布局**: H5 竖屏 1080×1920，顶部双列(上一局结果+排行榜)，下方单列(弹幕+历史猜测)
- **主题**: 17 种主题（11 种高亮度浅色主题 + 6 种直播专用高对比度主题），通过 CSS 自定义属性 + `data-theme` 属性切换
- **历史猜测**: 去重按相似度降序，猜中排最前，不在词库排最后
- **接近提示**: 得分 ≥0.6 "接近了！"，≥0.8 "就差一点！"（猜中不触发），3秒自动消失
- **进度条**: 标题下方显示 N/120 进度
- **拼音提示**: 第60轮开始提示第一个字首字母，第90轮开始提示第二个字首字母，其他用*遮盖。提示文字显示"超过60、90轮会有拼音提示"
- **重复词**: 显示在弹幕中，标记"第N次"，不计入总猜测次数

## Data Files

- `vectors/vectors.json` — 词向量 (word→float[]，JSON map，~1GB，腾讯词向量)
- `common_words.txt` — 候选目标词 (300个两字中文词，按10维度筛选)
- `backend/data/game.db` — SQLite 数据库 (JPA ddl-auto:update 自动创建)

## Word Processing Scripts

`vectors/` 目录下的 Python 脚本用于处理词库：
- `filter_words.py` — 按维度特征筛选词语
- `expand_words*.py` — 扩展词库
- `select_best.py` — 每个维度选取最突出的词
- `expand_all.py` — 从词向量中搜索符合条件的两字词

运行脚本需先加载 `vectors.json`（约 1GB），耗时较长

## Relative Paths

后端配置使用相对路径，**必须在 `backend/` 目录下运行**:
- 向量: `../vectors/vectors.json`
- 词库: `../common_words.txt`
- 数据库: `./data/game.db`

## Dependencies

- 后端新增 `pinyin4j` 依赖用于中文转拼音，添加依赖后需重启后端

## Live Streaming Themes

6 种直播专用高对比度主题，适合抖音等平台推流：
- **直播白**: 纯白背景 + 纯黑文字 + 红色强调，最高对比度
- **直播黑**: 纯黑背景 + 白色文字 + 青色霓虹，科技感
- **直播蓝**: 深蓝背景 + 白色文字 + 黄色强调，科技感
- **直播紫**: 深紫背景 + 白色文字 + 黄色强调，梦幻感
- **直播红**: 深红背景 + 白色文字 + 黄色强调，热情感
- **直播绿**: 深绿背景 + 白色文字 + 黄色强调，清新感

直播主题特点：高对比度、高饱和度、纯色背景（无渐变）、醒目强调色

## Radar Chart

雷达图显示目标词的 10 维语义画像，作为历史猜测区域的背景水印：
- 数值显示时乘以 2，让图形更明显
- 通过 `/api/dimensions` 接口获取目标词维度分数
- 前端在 `GuessHistory.jsx` 中使用 react-chartjs-2 绘制
