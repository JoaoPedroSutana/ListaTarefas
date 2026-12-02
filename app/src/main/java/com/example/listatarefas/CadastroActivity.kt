package com.example.listatarefas

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.listatarefas.data.TarefaDaoSQLite
import com.example.listatarefas.databinding.CadastroTarefasBinding
import com.example.listatarefas.model.Tarefa
import com.example.listatarefas.notifications.TarefaLembreteAgendador
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CadastroActivity : AppCompatActivity() {

    private lateinit var binding: CadastroTarefasBinding
    private lateinit var tarefaDao: TarefaDaoSQLite
    private var tarefaId: Long? = null
    private var tarefaOriginal: Tarefa? = null
    private var tipoAgendamentoSelecionado: TipoAgendamento? = null
    private var valorAgendamentoSelecionado: String? = null

    private val pedidoPermissaoNotificacao = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissaoConcedida ->
        if (permissaoConcedida) {
            salvarTarefa()
        } else {
            binding.switchNotificacao.isChecked = false
            Toast.makeText(this, R.string.permissao_notificacao_negada, Toast.LENGTH_LONG).show()
        }
    }

    private enum class TipoAgendamento(
        val valorNoBanco: String,
        val recursoRotulo: Int
    ) {
        DATA("DATA", R.string.tipo_data_especifica),
        DIARIA("DIARIA", R.string.tipo_diaria),
        DIA_MES("DIA_MES", R.string.tipo_dia_mes),
        DIA_SEMANA("DIA_SEMANA", R.string.tipo_dia_semana),
        INTERVALO_DIAS("INTERVALO_DIAS", R.string.tipo_intervalo_dias)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = CadastroTarefasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tarefaDao = TarefaDaoSQLite(this)
        ajustarPaddingBarrasSistema()
        configurarCampoAgendamento()
        configurarSwitchPeriodica()
        configurarSwitchesNotificacao()

        tarefaId = intent.getLongExtra(EXTRA_TAREFA_ID, 0L).takeIf { it > 0L }
        tarefaId?.let(::carregarTarefa)

        binding.btnCancelarTarefa.setOnClickListener {
            finish()
        }

        binding.btnSalvarTarefa.setOnClickListener {
            salvarTarefa()
        }
    }

    private fun ajustarPaddingBarrasSistema() {
        val paddingEsquerdoInicial = binding.root.paddingLeft
        val paddingSuperiorInicial = binding.root.paddingTop
        val paddingDireitoInicial = binding.root.paddingRight
        val paddingInferiorInicial = binding.root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val barrasSistema = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                paddingEsquerdoInicial + barrasSistema.left,
                paddingSuperiorInicial + barrasSistema.top,
                paddingDireitoInicial + barrasSistema.right,
                paddingInferiorInicial + barrasSistema.bottom
            )
            insets
        }
    }

    private fun configurarCampoAgendamento() {
        binding.edtAgendamento.setOnClickListener {
            mostrarOpcoesAgendamento()
        }
    }

    private fun mostrarOpcoesAgendamento() {
        val tiposDisponiveis = if (binding.switchPeriodica.isChecked) {
            listOf(
                TipoAgendamento.DIARIA,
                TipoAgendamento.DIA_MES,
                TipoAgendamento.DIA_SEMANA,
                TipoAgendamento.INTERVALO_DIAS
            )
        } else {
            listOf(
                TipoAgendamento.DATA,
                TipoAgendamento.DIARIA,
                TipoAgendamento.DIA_MES,
                TipoAgendamento.DIA_SEMANA,
                TipoAgendamento.INTERVALO_DIAS
            )
        }
        val opcoes = tiposDisponiveis.map { getString(it.recursoRotulo) }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.selecione_agendamento)
            .setItems(opcoes.toTypedArray()) { _, indice ->
                when (tiposDisponiveis[indice]) {
                    TipoAgendamento.DATA -> mostrarSeletorData()
                    TipoAgendamento.DIARIA -> definirAgendamento(
                        TipoAgendamento.DIARIA,
                        "1",
                        getString(R.string.resumo_diaria)
                    )
                    TipoAgendamento.DIA_MES -> mostrarSeletorDiaDoMes()
                    TipoAgendamento.DIA_SEMANA -> mostrarSeletorDiaDaSemana()
                    TipoAgendamento.INTERVALO_DIAS -> mostrarSeletorIntervaloDias()
                }
            }
            .show()
    }

    private fun mostrarSeletorData() {
        val hoje = Calendar.getInstance()
        val dataInicial = if (tipoAgendamentoSelecionado == TipoAgendamento.DATA) {
            valorAgendamentoSelecionado?.let(::lerDataSalva)
        } else {
            null
        } ?: hoje

        val seletorData = DatePickerDialog(
            this,
            { _, ano, mes, diaDoMes ->
                val dataSelecionada = Calendar.getInstance().apply {
                    set(ano, mes, diaDoMes, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val dataParaSalvar = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    .format(dataSelecionada.time)
                val dataExibida = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    .format(dataSelecionada.time)
                definirAgendamento(
                    TipoAgendamento.DATA,
                    dataParaSalvar,
                    getString(R.string.resumo_data, dataExibida)
                )
            },
            dataInicial.get(Calendar.YEAR),
            dataInicial.get(Calendar.MONTH),
            dataInicial.get(Calendar.DAY_OF_MONTH)
        )
        val primeiroInstanteHoje = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        seletorData.datePicker.minDate = primeiroInstanteHoje.timeInMillis
        seletorData.show()
    }

    private fun mostrarSeletorDiaDoMes() {
        val dias = (1..31).map { it.toString() }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dias_mes_titulo)
            .setItems(dias) { _, indice ->
                val diaDoMes = indice + 1
                definirAgendamento(
                    TipoAgendamento.DIA_MES,
                    diaDoMes.toString(),
                    getString(R.string.resumo_dia_mes, diaDoMes)
                )
            }
            .show()
    }

    private fun mostrarSeletorDiaDaSemana() {
        val diasDaSemana = resources.getStringArray(R.array.dias_semana)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dias_semana_titulo)
            .setItems(diasDaSemana) { _, indice ->
                definirAgendamento(
                    TipoAgendamento.DIA_SEMANA,
                    (indice + 1).toString(),
                    getString(R.string.resumo_dia_semana, diasDaSemana[indice])
                )
            }
            .show()
    }

    private fun mostrarSeletorIntervaloDias() {
        val campoIntervalo = EditText(this).apply {
            hint = getString(R.string.exemplo_intervalo)
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.tipo_intervalo_dias)
            .setView(campoIntervalo)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.ok, null)
            .create()

        dialogo.setOnShowListener {
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val intervalo = campoIntervalo.text.toString().toIntOrNull()
                if (intervalo == null || intervalo < 1) {
                    campoIntervalo.error = getString(R.string.intervalo_invalido)
                } else {
                    definirAgendamento(
                        TipoAgendamento.INTERVALO_DIAS,
                        intervalo.toString(),
                        getString(R.string.resumo_intervalo, intervalo)
                    )
                    dialogo.dismiss()
                }
            }
        }
        dialogo.show()
    }

    private fun lerDataSalva(valor: String): Calendar? {
        val dataInterpretada = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }.parse(valor)
        }.getOrNull() ?: return null

        return Calendar.getInstance().apply { time = dataInterpretada }
    }

    private fun definirAgendamento(
        tipo: TipoAgendamento,
        valor: String,
        resumo: String
    ) {
        tipoAgendamentoSelecionado = tipo
        valorAgendamentoSelecionado = valor
        binding.edtAgendamento.setText(resumo)
        binding.inputLayoutAgendamento.error = null
    }

    private fun resumoDoAgendamento(tipo: TipoAgendamento, valor: String): String {
        return when (tipo) {
            TipoAgendamento.DATA -> {
                val data = lerDataSalva(valor)
                val dataFormatada = data?.let {
                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(it.time)
                } ?: valor
                getString(R.string.resumo_data, dataFormatada)
            }
            TipoAgendamento.DIARIA -> getString(R.string.resumo_diaria)
            TipoAgendamento.DIA_MES -> valor.toIntOrNull()?.let {
                getString(R.string.resumo_dia_mes, it)
            } ?: valor
            TipoAgendamento.DIA_SEMANA -> {
                val indiceDia = valor.toIntOrNull()?.minus(1)
                val diasDaSemana = resources.getStringArray(R.array.dias_semana)
                val diaDaSemana = indiceDia?.let { diasDaSemana.getOrNull(it) }
                diaDaSemana?.let { getString(R.string.resumo_dia_semana, it) } ?: valor
            }
            TipoAgendamento.INTERVALO_DIAS -> valor.toIntOrNull()?.let {
                getString(R.string.resumo_intervalo, it)
            } ?: valor
        }
    }

    private fun carregarTarefa(id: Long) {
        val tarefa = tarefaDao.buscarPorId(id) ?: return
        tarefaOriginal = tarefa
        binding.txtHeaderNovaTarefa.setText(R.string.editar_tarefa)
        binding.edtTituloTarefa.setText(tarefa.titulo)
        binding.edtDescricaoTarefa.setText(tarefa.descricao.orEmpty())

        if (tarefa.tipo == "PERIODICA") {
            binding.switchPeriodica.isChecked = true
        }
        binding.switchNotificacao.isChecked = tarefa.notificacaoAtiva
        binding.switchImportante.isChecked = tarefa.importante

        val tipoAgendamento = TipoAgendamento.values()
            .firstOrNull { it.valorNoBanco == tarefa.agendamentoTipo }
        val valorAgendamento = tarefa.agendamentoValor
        if (tipoAgendamento != null && valorAgendamento != null) {
            definirAgendamento(
                tipoAgendamento,
                valorAgendamento,
                resumoDoAgendamento(tipoAgendamento, valorAgendamento)
            )
        }
    }

    private fun salvarTarefa() {
        val titulo = binding.edtTituloTarefa.text?.toString()?.trim().orEmpty()
        if (titulo.isBlank()) {
            binding.inputLayoutTitulo.error = getString(R.string.titulo_obrigatorio)
            return
        }
        binding.inputLayoutTitulo.error = null

        val descricao = binding.edtDescricaoTarefa.text?.toString()?.trim()
        if (descricao.isNullOrBlank()) {
            binding.inputLayoutDescricao.error = getString(R.string.descricao_obrigatorio)
            return
        }

        if (!validarAgendamento()) return

        if (binding.switchNotificacao.isChecked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pedidoPermissaoNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        val tarefa = Tarefa(
            id = tarefaId ?: 0L,
            titulo = titulo,
            tipo = if (binding.switchPeriodica.isChecked) "PERIODICA" else "NORMAL",
            descricao = descricao?.takeIf { it.isNotEmpty() },
            importante = binding.switchImportante.isChecked,
            notificacaoAtiva = binding.switchNotificacao.isChecked,
            agendamentoTipo = tipoAgendamentoSelecionado?.valorNoBanco,
            agendamentoValor = valorAgendamentoSelecionado,
            horaNotificacao = if (binding.switchNotificacao.isChecked) {
                tarefaOriginal?.horaNotificacao ?: HORARIO_NOTIFICACAO_PADRAO
            } else {
                null
            },
            concluida = tarefaOriginal?.concluida ?: false
        )

        val idSalvo = if (tarefaId == null) {
            tarefaDao.inserir(tarefa).takeIf { it > 0L }
        } else {
            if (tarefaDao.atualizar(tarefa) > 0) tarefa.id else null
        }

        if (idSalvo != null) {
            TarefaLembreteAgendador.sincronizar(this, tarefa.copy(id = idSalvo))
            finish()
        } else {
            Toast.makeText(this, R.string.erro_salvar_tarefa, Toast.LENGTH_LONG).show()
        }
    }

    private fun validarAgendamento(): Boolean {
        val agendamentoObrigatorio =
            binding.switchPeriodica.isChecked || binding.switchNotificacao.isChecked
        if (agendamentoObrigatorio && tipoAgendamentoSelecionado == null) {
            binding.inputLayoutAgendamento.error = getString(R.string.agendamento_obrigatorio)
            return false
        }
        if (binding.switchPeriodica.isChecked && tipoAgendamentoSelecionado == TipoAgendamento.DATA) {
            binding.inputLayoutAgendamento.error = getString(R.string.periodo_para_periodica)
            return false
        }

        binding.inputLayoutAgendamento.error = null
        return true
    }

    private fun configurarSwitchPeriodica() {
        binding.switchPeriodica.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && tipoAgendamentoSelecionado == TipoAgendamento.DATA) {
                tipoAgendamentoSelecionado = null
                valorAgendamentoSelecionado = null
                binding.edtAgendamento.text?.clear()
                binding.inputLayoutAgendamento.error = null
            }
        }
    }

    private fun configurarSwitchesNotificacao() {
        binding.switchImportante.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                binding.switchNotificacao.isChecked = true
            }
        }

        binding.switchNotificacao.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked && binding.switchImportante.isChecked) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.aviso)
                    .setMessage(R.string.aviso_notificacao_importante)
                    .setPositiveButton(R.string.entendido) { dialogo, _ ->
                        dialogo.dismiss()
                    }
                    .show()
            }
        }
    }

    companion object {
        const val EXTRA_TAREFA_ID = "com.example.listatarefas.EXTRA_TAREFA_ID"
        private const val HORARIO_NOTIFICACAO_PADRAO = "09:00"
    }
}
