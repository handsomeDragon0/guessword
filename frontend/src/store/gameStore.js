import { create } from 'zustand'

export const useGameStore = create((set, get) => ({
  // 基础状态
  gameId: null,
  targetLength: 0,
  targetWord: '',
  previousAnswer: '',
  previousWinner: '',  // 上一局胜出者
  isActive: true,
  winner: '',
  leaderboard: [],

  // 猜测状态
  guessCount: 0,
  currentSubmissions: [],     // [{word, players}] 实时弹幕队列
  guessHistory: [],           // [{guessNumber, word, score, correct, inVocab}]
  lastGuessResult: null,      // 最新猜测结果

  // 拼音提示
  pinyinHint: null,           // {displayPinyins, revealed, active, pinyinCount}

  // Actions
  updateGameState: (state) => set({
    gameId: state.gameId,
    targetLength: state.targetWordLength,
    isActive: state.active,
    targetWord: state.debugAnswer,
    winner: state.winner || '',
    guessCount: state.guessCount || 0,
    currentSubmissions: state.currentSubmissions || [],
    guessHistory: state.guessHistory || [],
    pinyinHint: state.pinyinHint || null,
  }),

  setLeaderboard: (leaderboard) => set({ leaderboard }),

  // 实时弹幕
  addSubmission: (word, player, duplicate = false, wordCount = 1) => set((state) => {
    const newSubs = [...state.currentSubmissions, { word, players: [player], duplicate, wordCount }]
    // 保持最近50条
    if (newSubs.length > 50) {
      return { currentSubmissions: newSubs.slice(-50) }
    }
    return { currentSubmissions: newSubs }
  }),

  // 猜测结果
  addGuessResult: (result) => set((state) => {
    // 更新弹幕队列中对应词语的分数
    const newSubs = state.currentSubmissions.map((sub) => {
      if (sub.word === result.word && !sub.score) {
        return { ...sub, score: result.score, inVocab: result.inVocab, correct: result.correct }
      }
      return sub
    })
    return {
      currentSubmissions: newSubs,
      guessHistory: [...state.guessHistory, {
        guessNumber: result.guessNumber,
        word: result.word,
        score: result.score,
        correct: result.correct,
        inVocab: result.inVocab,
        contributors: [result.player],
      }],
      lastGuessResult: result,
      guessCount: result.guessNumber,
    }
  }),

  // 获胜
  setWinner: (winner, word) => set({
    isActive: false,
    previousAnswer: word,
    previousWinner: winner,
    targetWord: word,
    winner: winner,
  }),

  // 更新拼音提示
  updatePinyinHint: (hint) => set({ pinyinHint: hint }),

  // 新游戏
  startNewGame: (gameId) => set((state) => ({
    gameId: gameId,
    isActive: true,
    winner: '',
    // 保留 previousAnswer 和 previousWinner 用于显示上一局结果
    targetWord: '',
    guessCount: 0,
    currentSubmissions: [],
    guessHistory: [],
    lastGuessResult: null,
    pinyinHint: null,
  })),
}))
