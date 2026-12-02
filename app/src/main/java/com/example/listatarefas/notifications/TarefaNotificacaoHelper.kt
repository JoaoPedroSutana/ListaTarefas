package com.example.listatarefas.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.listatarefas.MainActivity
import com.example.listatarefas.R
import com.example.listatarefas.model.Tarefa

object TarefaNotificacaoHelper {

    private const val ID_CANAL = "lembretes_tarefas"

    fun mostrar(context: Context, tarefa: Tarefa) {
        criarCanal(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            tarefa.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificacao = NotificationCompat.Builder(context, ID_CANAL)
            .setSmallIcon(R.drawable.baseline_checklist_24)
            .setContentTitle(tarefa.titulo)
            .setContentText(
                tarefa.descricao?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.lembrete_tarefa_texto)
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val gerenciadorNotificacoes = NotificationManagerCompat.from(context)
        if (gerenciadorNotificacoes.areNotificationsEnabled()) {
            runCatching {
                gerenciadorNotificacoes.notify(tarefa.id.toInt(), notificacao)
            }
        }
    }

    private fun criarCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val canal = NotificationChannel(
            ID_CANAL,
            context.getString(R.string.canal_lembretes_nome),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.canal_lembretes_descricao)
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(canal)
    }
}
