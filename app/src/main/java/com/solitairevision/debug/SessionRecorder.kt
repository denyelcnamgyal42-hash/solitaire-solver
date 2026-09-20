package com.solitairevision.debug

import android.content.Context
import java.io.File

class SessionRecorder(context: Context) {
    private val directory=File(context.filesDir,"replays").apply { mkdirs() }
    fun append(record: ReplayRecord) = synchronized(lock) {
        val current=File(directory,"current.jsonl")
        if(current.length()>2_000_000) {
            current.renameTo(File(directory,"${System.currentTimeMillis()}.jsonl"))
            directory.listFiles().orEmpty().filter { it.name!="current.jsonl" }.sortedByDescending { it.lastModified() }.drop(4).forEach { it.delete() }
        }
        current.appendText(ReplayCodec.encode(record)+"\n")
    }
    fun export(): String = synchronized(lock) {
        directory.listFiles().orEmpty().sortedBy { it.lastModified() }.joinToString("") { it.readText() }
    }
    fun clear() = synchronized(lock) { directory.listFiles().orEmpty().forEach { it.delete() } }
    companion object { private val lock=Any() }
}
