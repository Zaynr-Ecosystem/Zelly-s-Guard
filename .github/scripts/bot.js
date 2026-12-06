const mineflayer = require('mineflayer')

console.log("Starting Mineflayer bot...")

const bot = mineflayer.createBot({
  host: 'localhost',
  port: 25565,
  username: 'GuardBot',
  version: false // auto-detect
})

bot.on('spawn', () => {
  console.log("Bot spawned!")
  // Walk forward
  bot.setControlState('forward', true)
  
  setTimeout(() => {
    bot.setControlState('forward', false)
    console.log("Walk test complete.")
    process.exit(0)
  }, 5000)
})

bot.on('error', err => console.log(err))
bot.on('end', () => console.log('Bot disconnected'))
