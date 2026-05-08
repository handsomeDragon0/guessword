import { useEffect } from 'react'
import { Client } from '@stomp/stompjs'
import SockJS from 'sockjs-client'
import { useGameStore } from '../store/gameStore'

export function useWebSocket() {
  const addSubmission = useGameStore((state) => state.addSubmission)
  const addGuessResult = useGameStore((state) => state.addGuessResult)
  const setWinner = useGameStore((state) => state.setWinner)
  const startNewGame = useGameStore((state) => state.startNewGame)
  const updatePinyinHint = useGameStore((state) => state.updatePinyinHint)

  useEffect(() => {
    const client = new Client({
      webSocketFactory: () => {
        return new SockJS('/ws/game')
      },
      reconnectDelay: 5000,
      onConnect: () => {
        console.log('WebSocket 已连接')
        client.subscribe('/topic/game', (message) => {
          const data = JSON.parse(message.body)
          console.log('收到消息:', data)

          switch (data.type) {
            case 'word_submitted':
              console.log('添加弹幕:', data.word, data.player)
              addSubmission(data.word, data.player, data.duplicate, data.wordCount)
              break

            case 'guess_result':
              console.log('添加猜测结果:', data)
              addGuessResult(data)
              break

            case 'game_won':
              setWinner(data.winner, data.word)
              break

            case 'new_game':
              startNewGame(data.gameId)
              break

            case 'pinyin_hint':
              updatePinyinHint({
                displayPinyins: data.displayPinyins,
                revealed: data.revealed,
                active: data.active,
                pinyinCount: data.pinyinCount,
              })
              break
          }
        })
      },
      onDisconnect: () => {
        console.log('WebSocket 断开连接')
      },
      onStompError: (frame) => {
        console.error('STOMP 错误:', frame)
      },
      onWebSocketError: (event) => {
        console.error('WebSocket 错误:', event)
      },
    })

    client.activate()

    return () => {
      client.deactivate()
    }
  }, [])
}
