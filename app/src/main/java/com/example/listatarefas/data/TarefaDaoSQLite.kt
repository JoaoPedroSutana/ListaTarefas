package com.example.listatarefas.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.listatarefas.model.Tarefa

class TarefaDaoSQLite(context: Context) : TarefaDao {

    private val banco = BancoHelper(context)

    override fun listarTodas(): List<Tarefa> {
        val tarefas = mutableListOf<Tarefa>()
        val cursor = banco.readableDatabase.query(
            BancoHelper.TABELA_TAREFAS,
            null,
            null,
            null,
            null,
            null,
            "${BancoHelper.COL_IMPORTANTE} DESC, ${BancoHelper.COL_ID} DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                tarefas.add(cursorParaTarefa(it))
            }
        }
        return tarefas
    }

    override fun listarConcluidas(): List<Tarefa> {
        return listarTodas().filter { it.concluida && it.tipo != "PERIODICA" }
    }

    override fun listarParaTelaPrincipal(): List<Tarefa> {
        return listarTodas().filter { !it.concluida || it.tipo == "PERIODICA" }
    }

    override fun buscarPorId(id: Long): Tarefa? {
        val cursor = banco.readableDatabase.query(
            BancoHelper.TABELA_TAREFAS,
            null,
            "${BancoHelper.COL_ID} = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )

        return cursor.use {
            if (it.moveToFirst()) cursorParaTarefa(it) else null
        }
    }

    override fun inserir(tarefa: Tarefa): Long {
        return banco.writableDatabase.insert(
            BancoHelper.TABELA_TAREFAS,
            null,
            tarefaParaContentValues(tarefa)
        )
    }

    override fun atualizar(tarefa: Tarefa): Int {
        return banco.writableDatabase.update(
            BancoHelper.TABELA_TAREFAS,
            tarefaParaContentValues(tarefa),
            "${BancoHelper.COL_ID} = ?",
            arrayOf(tarefa.id.toString())
        )
    }

    override fun excluir(id: Long): Int {
        return banco.writableDatabase.delete(
            BancoHelper.TABELA_TAREFAS,
            "${BancoHelper.COL_ID} = ?",
            arrayOf(id.toString())
        )
    }

    private fun tarefaParaContentValues(tarefa: Tarefa) = ContentValues().apply {
        put(BancoHelper.COL_TITULO, tarefa.titulo)
        put(BancoHelper.COL_TIPO, tarefa.tipo)
        put(BancoHelper.COL_DESCRICAO, tarefa.descricao)
        put(BancoHelper.COL_IMPORTANTE, if (tarefa.importante) 1 else 0)
        put(BancoHelper.COL_NOTIFICACAO_ATIVA, if (tarefa.notificacaoAtiva) 1 else 0)
        put(BancoHelper.COL_AGENDAMENTO_TIPO, tarefa.agendamentoTipo)
        put(BancoHelper.COL_AGENDAMENTO_VALOR, tarefa.agendamentoValor)
        put(BancoHelper.COL_HORA_NOTIFICACAO, tarefa.horaNotificacao)
        put(BancoHelper.COL_CONCLUIDA, if (tarefa.concluida) 1 else 0)
    }

    private fun cursorParaTarefa(cursor: Cursor) = Tarefa(
        id = cursor.getLong(cursor.getColumnIndexOrThrow(BancoHelper.COL_ID)),
        titulo = cursor.getString(cursor.getColumnIndexOrThrow(BancoHelper.COL_TITULO)),
        tipo = cursor.getString(cursor.getColumnIndexOrThrow(BancoHelper.COL_TIPO)),
        descricao = cursor.getString(cursor.getColumnIndexOrThrow(BancoHelper.COL_DESCRICAO)),
        importante = cursor.getInt(cursor.getColumnIndexOrThrow(BancoHelper.COL_IMPORTANTE)) == 1,
        notificacaoAtiva = cursor.getInt(
            cursor.getColumnIndexOrThrow(BancoHelper.COL_NOTIFICACAO_ATIVA)
        ) == 1,
        agendamentoTipo = cursor.getString(
            cursor.getColumnIndexOrThrow(BancoHelper.COL_AGENDAMENTO_TIPO)
        ),
        agendamentoValor = cursor.getString(
            cursor.getColumnIndexOrThrow(BancoHelper.COL_AGENDAMENTO_VALOR)
        ),
        horaNotificacao = cursor.getString(
            cursor.getColumnIndexOrThrow(BancoHelper.COL_HORA_NOTIFICACAO)
        ),
        concluida = cursor.getInt(cursor.getColumnIndexOrThrow(BancoHelper.COL_CONCLUIDA)) == 1
    )
}
