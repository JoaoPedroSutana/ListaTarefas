package com.example.listatarefas.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BancoHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, NOME_BANCO, null, VERSAO_BANCO) {

    override fun onCreate(db: SQLiteDatabase) {
        criarTabelaTarefas(db, TABELA_TAREFAS)
    }

    private fun criarTabelaTarefas(db: SQLiteDatabase, nomeTabela: String) {
        db.execSQL(
            """
            CREATE TABLE $nomeTabela (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITULO TEXT NOT NULL,
                $COL_TIPO TEXT NOT NULL CHECK ($COL_TIPO IN ('PERIODICA', 'NORMAL')),
                $COL_DESCRICAO TEXT,
                $COL_IMPORTANTE INTEGER NOT NULL DEFAULT 0,
                $COL_NOTIFICACAO_ATIVA INTEGER NOT NULL DEFAULT 0,
                $COL_AGENDAMENTO_TIPO TEXT,
                $COL_AGENDAMENTO_VALOR TEXT,
                $COL_HORA_NOTIFICACAO TEXT,
                $COL_CONCLUIDA INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, versaoAntiga: Int, versaoNova: Int) {
        if (versaoAntiga < 3) {
            val tabelaNova = "${TABELA_TAREFAS}_nova"
            db.execSQL("DROP TABLE IF EXISTS $tabelaNova")
            criarTabelaTarefas(db, tabelaNova)
            db.execSQL(
                """
                INSERT INTO $tabelaNova (
                    $COL_ID,
                    $COL_TITULO,
                    $COL_TIPO,
                    $COL_DESCRICAO,
                    $COL_IMPORTANTE,
                    $COL_NOTIFICACAO_ATIVA,
                    $COL_AGENDAMENTO_TIPO,
                    $COL_AGENDAMENTO_VALOR,
                    $COL_HORA_NOTIFICACAO,
                    $COL_CONCLUIDA
                )
                SELECT
                    $COL_ID,
                    $COL_TITULO,
                    CASE WHEN $COL_TIPO = 'PERIODICA' THEN 'PERIODICA' ELSE 'NORMAL' END,
                    $COL_DESCRICAO,
                    $COL_IMPORTANTE,
                    $COL_NOTIFICACAO_ATIVA,
                    $COL_AGENDAMENTO_TIPO,
                    $COL_AGENDAMENTO_VALOR,
                    $COL_HORA_NOTIFICACAO,
                    $COL_CONCLUIDA
                FROM $TABELA_TAREFAS
                """.trimIndent()
            )
            db.execSQL("DROP TABLE $TABELA_TAREFAS")
            db.execSQL("ALTER TABLE $tabelaNova RENAME TO $TABELA_TAREFAS")
        }
    }

    companion object {
        const val NOME_BANCO = "tarefas.db"
        const val VERSAO_BANCO = 3
        const val TABELA_TAREFAS = "tarefas"

        const val COL_ID = "id"
        const val COL_TITULO = "titulo"
        const val COL_TIPO = "tipo"
        const val COL_DESCRICAO = "descricao"
        const val COL_IMPORTANTE = "importante"
        const val COL_NOTIFICACAO_ATIVA = "notificacao_ativa"
        const val COL_AGENDAMENTO_TIPO = "agendamento_tipo"
        const val COL_AGENDAMENTO_VALOR = "agendamento_valor"
        const val COL_HORA_NOTIFICACAO = "hora_notificacao"
        const val COL_CONCLUIDA = "concluida"
    }
}