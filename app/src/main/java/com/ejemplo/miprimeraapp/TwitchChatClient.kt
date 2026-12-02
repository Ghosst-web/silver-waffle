package com.ejemplo.miprimeraapp

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.random.Random

data class ChatMessage(
    val platform: String,
    val user: String,
    val text: String
)

class TwitchChatClient(
    private val channel: String,
    private val onMessage: (ChatMessage) -> Unit,
    private val onStatus: (String) -> Unit
) {
    @Volatile
    private var running = false
    private var socket: SSLSocket? = null
    private var thread: Thread? = null

    fun start() {
        val cleanChannel = channel.trim().lowercase().removePrefix("@")
        if (cleanChannel.isEmpty()) {
            onStatus("Sin canal de Twitch")
            return
        }

        running = true
        thread = Thread {
            try {
                onStatus("Conectando a #$cleanChannel...")
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSocket = factory.createSocket("irc.chat.twitch.tv", 6697) as SSLSocket
                socket = sslSocket

                val writer = BufferedWriter(OutputStreamWriter(sslSocket.outputStream, Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(sslSocket.inputStream, Charsets.UTF_8))

                val nick = "justinfan${Random.nextInt(10000, 99999)}"
                writer.write("PASS SCHMOOPIIE\r\n")
                writer.write("NICK $nick\r\n")
                writer.write("JOIN #$cleanChannel\r\n")
                writer.flush()

                onStatus("Conectado a Twitch: #$cleanChannel")

                while (running) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("PING")) {
                        writer.write("PONG :tmi.twitch.tv\r\n")
                        writer.flush()
                    } else if (line.contains("PRIVMSG #$cleanChannel :")) {
                        val user = line.substringAfter(":", "").substringBefore("!", "")
                        val msg = line.substringAfter("PRIVMSG #$cleanChannel :", "")
                        if (user.isNotEmpty() && msg.isNotEmpty()) {
                            onMessage(ChatMessage("Twitch", user, msg))
                        }
                    }
                }
            } catch (e: Exception) {
                if (running) {
                    onStatus("Error chat: ${e.message ?: "desconexión"}")
                }
            }
        }
        thread?.start()
    }

    fun stop() {
        running = false
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        thread?.interrupt()
    }
}
