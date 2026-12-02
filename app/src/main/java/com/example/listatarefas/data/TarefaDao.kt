package com.example.listatarefas.data

import com.example.listatarefas.model.Tarefa

interface TarefaDao {
    fun listarTodas(): List<Tarefa>
    fun buscarPorId(id: Long): Tarefa?
    fun inserir(tarefa: Tarefa): Long
    fun atualizar(tarefa: Tarefa): Int
    fun excluir(id: Long): Int
    fun listarConcluidas(): List<Tarefa>
    fun listarParaTelaPrincipal(): List<Tarefa>
}
