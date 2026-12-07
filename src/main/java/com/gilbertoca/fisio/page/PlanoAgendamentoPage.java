package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.enums.PagamentoOrigem;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import com.gilbertoca.fisio.service.SessaoService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.click.control.Checkbox;
import org.apache.click.control.Form;
import org.apache.click.control.HiddenField;
import org.apache.click.control.Option;
import org.apache.click.control.Select;
import org.apache.click.control.Submit;
import org.apache.click.control.TextField;
import org.apache.click.extras.control.DateField;
import org.apache.click.util.Bindable;

/**
 * Agendamento em lote das sessões de um plano de tratamento (recorrência
 * semanal). A recepção escolhe a data inicial, os dias da semana, o horário e
 * a quantidade; o cliente, o profissional, a modalidade e o plano vêm travados
 * do plano — evitando vincular a sessão ao ciclo errado.
 *
 * Cada sessão gerada nasce TRATAMENTO/AGENDADA, já com plano_id. O
 * {@link SessaoService#agendarLote} grava o lote em uma única transação:
 * valida o saldo do pacote (previstas - realizadas - faltas - agendadas) e os
 * conflitos de agenda; se uma sessão falhar, nenhuma é criada.
 */
public class PlanoAgendamentoPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    /** Teto de segurança para um único lote (evita recorrências infinitas). */
    private static final int MAXIMO_POR_LOTE = 100;

    @Bindable protected Integer planoId;

    private final HiddenField planoIdField = new HiddenField("planoId", Integer.class);
    private final DateField campoInicio = new DateField("inicio", "Data de início:", true);
    private final TextField campoHorario = new TextField("horario", "Horário (HH:mm):", true);
    private final TextField campoQuantidade = new TextField("quantidade", "Quantidade de sessões:", true);

    /** Checkboxes na ordem de {@link #DIAS}; o índice liga o controle ao dia. */
    private final Checkbox[] dias = {
        new Checkbox("seg", "Segunda"),
        new Checkbox("ter", "Terça"),
        new Checkbox("qua", "Quarta"),
        new Checkbox("qui", "Quinta"),
        new Checkbox("sex", "Sexta"),
        new Checkbox("sab", "Sábado"),
        new Checkbox("dom", "Domingo")
    };
    private static final DayOfWeek[] DIAS = {
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
    };

    private final Select selectPagamento = new Select("pagamentoOrigem", "Origem do pagamento:", true);
    private final Form form = new Form("form");

    private final PlanoTratamentoService planoService = new PlanoTratamentoService();
    private final SessaoService sessaoService = new SessaoService();

    private PlanoTratamento plano;

    public PlanoAgendamentoPage() {
        form.setNoLayout(true);

        // Data no padrão brasileiro (o default do DateField é localizado e
        // pouco previsível). O calendário do click-extras continua ativo.
        campoInicio.setFormatPattern("dd/MM/yyyy");
        campoInicio.setFocus(true);
        campoHorario.setSize(6);
        campoQuantidade.setSize(4);

        // O Click trata o primeiro item como opção default: o vazio garante
        // que escolher "Particular" seja uma seleção válida (required).
        selectPagamento.add(Option.EMPTY_OPTION);
        selectPagamento.add(new Option(PagamentoOrigem.PARTICULAR.name(),
                PagamentoOrigem.PARTICULAR.toString()));
        selectPagamento.add(new Option(PagamentoOrigem.CONVENIO.name(),
                PagamentoOrigem.CONVENIO.toString()));
        selectPagamento.setValue(PagamentoOrigem.PARTICULAR.name());

        form.add(planoIdField);
        form.add(campoInicio);
        form.add(campoHorario);
        form.add(campoQuantidade);
        for (Checkbox dia : dias) {
            form.add(dia);
        }
        form.add(selectPagamento);
        form.add(new Submit("agendar", "Agendar sessões", this, "onAgendarClick"));
        form.add(new Submit("cancelar", "Cancelar", this, "onCancelClick"));

        addControl(form);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Agendar sessões do plano");
    }

    @Override
    public void onGet() {
        super.onGet();
        if (planoId == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        plano = planoService.get(planoId);
        if (plano == null || !plano.isAtivo()) {
            avisar("Plano de tratamento não encontrado ou não está ativo.");
            setRedirect(ClienteViewPage.class);
            return;
        }
        planoIdField.setValueObject(planoId);
        campoInicio.setDate(new Date());
    }

    @Override
    public void onRender() {
        super.onRender();
        if (plano != null) {
            addModel("plano", plano);
        }
    }

    public boolean onAgendarClick() {
        Integer idPlano = planoId != null ? planoId : (Integer) planoIdField.getValueObject();
        if (idPlano == null) {
            form.setError("Plano de tratamento não informado.");
            return true;
        }
        // No POST o ciclo onGet não roda: recarrega o plano para o contexto
        // da tela e para a mensagem de retorno.
        if (plano == null || !idPlano.equals(plano.getId())) {
            plano = planoService.get(idPlano);
        }
        if (plano == null) {
            form.setError("Plano de tratamento não encontrado.");
            return true;
        }
        if (!plano.isAtivo()) {
            form.setError("O plano " + plano.getTitulo() + " não está ativo.");
            return true;
        }
        if (!form.isValid()) {
            return true;
        }

        LocalDate inicio;
        LocalTime hora;
        int quantidade;
        try {
            inicio = campoInicio.getDate().toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            hora = LocalTime.parse(campoHorario.getValue().trim());
            quantidade = Integer.parseInt(campoQuantidade.getValue().trim());
        } catch (RuntimeException ex) {
            form.setError("Informe data, horário (HH:mm) e quantidade válidos.");
            return true;
        }

        if (quantidade < 1) {
            form.setError("A quantidade de sessões deve ser maior que zero.");
            return true;
        }
        if (quantidade > MAXIMO_POR_LOTE) {
            form.setError("Agende no máximo " + MAXIMO_POR_LOTE + " sessões por lote.");
            return true;
        }

        Set<DayOfWeek> diasEscolhidos = diasSelecionados();
        if (diasEscolhidos.isEmpty()) {
            form.setError("Selecione ao menos um dia da semana.");
            return true;
        }

        try {
            List<Sessao> sessoes = gerarSessoes(inicio, hora, quantidade, diasEscolhidos);
            sessaoService.agendarLote(plano.getId(), sessoes);
            avisar(quantidade + " sessão(ões) agendada(s) no plano " + plano.getTitulo() + ".");
            redirecionarParaCliente();
            return false;
        } catch (RuntimeException ex) {
            form.setError(ex.getMessage());
            return true;
        }
    }

    public boolean onCancelClick() {
        if (plano == null && planoId != null) {
            plano = planoService.get(planoId);
        }
        if (plano != null) {
            redirecionarParaCliente();
        } else {
            setRedirect(ClienteViewPage.class);
        }
        return false;
    }

    /**
     * Gera as sessões percorrendo o calendário a partir da data inicial e
     * aceitando apenas os dias da semana marcados, até completar a quantidade.
     */
    private List<Sessao> gerarSessoes(LocalDate inicio, LocalTime hora, int quantidade,
            Set<DayOfWeek> diasEscolhidos) {
        int duracaoMinutos = 50; // fallback consistente com o default do banco
        if (plano.getModalidade() != null && plano.getModalidade().getDuracaoMinutos() > 0) {
            duracaoMinutos = plano.getModalidade().getDuracaoMinutos();
        }
        PagamentoOrigem origem = PagamentoOrigem.valueOf(selectPagamento.getValue());

        List<Sessao> sessoes = new ArrayList<>(quantidade);
        LocalDate cursor = inicio;
        while (sessoes.size() < quantidade) {
            if (diasEscolhidos.contains(cursor.getDayOfWeek())) {
                LocalDateTime inicioSessao = LocalDateTime.of(cursor, hora);
                Sessao sessao = new Sessao();
                sessao.setCliente(plano.getCliente());
                sessao.setProfissional(plano.getProfissional());
                sessao.setModalidade(plano.getModalidade());
                sessao.setPlano(plano);
                sessao.setDataHoraInicio(inicioSessao);
                sessao.setDataHoraFim(inicioSessao.plusMinutes(duracaoMinutos));
                sessao.setSessaoTipo(SessaoTipo.TRATAMENTO);
                sessao.setPagamentoOrigem(origem);
                sessao.setSituacao(SessaoSituacao.AGENDADA);
                sessoes.add(sessao);
            }
            cursor = cursor.plusDays(1);
        }
        return sessoes;
    }

    private Set<DayOfWeek> diasSelecionados() {
        Set<DayOfWeek> selecionados = EnumSet.noneOf(DayOfWeek.class);
        for (int i = 0; i < dias.length; i++) {
            if (dias[i].isChecked()) {
                selecionados.add(DIAS[i]);
            }
        }
        return selecionados;
    }

    private void redirecionarParaCliente() {
        Map<String, Object> params = new HashMap<>();
        params.put("id", plano.getClienteId());
        setRedirect(ClienteSessaoViewPage.class, params);
    }

    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "sessao:adicionar" };
    }
}
