package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.Usuario;
import com.gilbertoca.fisio.service.ProfissionalService;
import com.gilbertoca.fisio.service.SessaoService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.apache.click.control.AbstractLink;
import org.apache.click.control.Column;
import org.apache.click.control.Form;
import org.apache.click.control.PageLink;
import org.apache.click.control.Table;
import org.apache.click.control.TablePaginator;
import org.apache.click.dataprovider.DataProvider;
import org.apache.click.extras.control.LinkDecorator;
import org.apache.click.util.Bindable;

/**
 * Minha agenda: visão operacional do profissional logado, por dia ou por
 * semana. Mostra os clientes que ele atenderá (ou atendeu) no período, com
 * horário, modalidade, tipo e situação; cada linha abre a sala de
 * atendimento.
 *
 * O vínculo usuário→profissional é opcional (V5). Quem não tem vínculo
 * (administrador, gerente, recepção) vê um aviso e o atalho para a agenda
 * completa em SessaoAtendimentoViewPage. A agenda usa o dia local do
 * servidor como referência quando nenhuma data é informada.
 */
public class MinhaAgendaPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Data-base do período (ISO yyyy-MM-dd); vazia = hoje. */
    @Bindable protected String data;
    /** "dia" (default) ou "semana". */
    @Bindable protected String periodo;

    private final ProfissionalService profissionalService = new ProfissionalService();
    private final SessaoService sessaoService = new SessaoService();

    private final Form formTable = new Form("formTable");
    private final Table table = new Table("table");
    private final PageLink visualizarLink = new PageLink("visualizar", "Visualizar",
            SessaoAtendimentoEditPage.class);

    private Profissional profissional;
    private List<Sessao> sessoes = List.of();

    public MinhaAgendaPage() {
        formTable.setNoLayout(true);
        table.setShowBanner(true);
        table.setSortable(true);
        table.setPaginator(new TablePaginator(table));

        Column inicioCol = new Column("dataHoraInicio", "Dia / Horário");
        inicioCol.setFormat("{0,date,dd/MM/yyyy HH:mm}");
        inicioCol.setSortable(true);
        table.addColumn(inicioCol);

        Column clienteCol = comLinkCliente(new Column("cliente.nome", "Cliente"));
        table.addColumn(clienteCol);

        table.addColumn(new Column("modalidade.nome", "Modalidade"));
        table.addColumn(new Column("sessaoTipo", "Tipo"));
        table.addColumn(new Column("situacao", "Situação"));

        Column actionsCol = new Column("actions", "Ações");
        // Sem propriedade "actions" no Sessao: coluna de ações nunca é ordenável.
        actionsCol.setSortable(false);
        AbstractLink[] links = new AbstractLink[] { visualizarLink };
        actionsCol.setDecorator(new LinkDecorator(table, links, "id"));
        table.addColumn(actionsCol);

        table.setDataProvider(new DataProvider<Sessao>() {
            @Override
            public List<Sessao> getData() {
                return sessoes;
            }
        });

        formTable.add(table);

        visualizarLink.setImageSrc("/assets/images/visualizar.svg");
        visualizarLink.setTitle("Visualizar");

        addControl(visualizarLink);
        addControl(formTable);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Minha agenda");
    }

    @Override
    public void onGet() {
        super.onGet();

        Usuario usuario = getUsuario();
        if (usuario == null || usuario.getProfissional() == null
                || usuario.getProfissional().getId() == null) {
            addModel("semVinculo", Boolean.TRUE);
            return;
        }

        profissional = profissionalService.get(usuario.getProfissional().getId());
        if (profissional == null) {
            addModel("semVinculo", Boolean.TRUE);
            return;
        }

        LocalDate base = parseData(data);
        boolean semana = "semana".equalsIgnoreCase(periodo);
        LocalDate inicioDia = semana
                ? base.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                : base;
        LocalDate fimDia = inicioDia.plusDays(semana ? 7 : 1);

        sessoes = sessaoService.listarAgendaDoProfissional(
                profissional.getId(), inicioDia.atStartOfDay(), fimDia.atStartOfDay());

        addModel("semVinculo", Boolean.FALSE);
        addModel("profissional", profissional);
        addModel("sessoes", sessoes);
        addModel("periodo", semana ? "semana" : "dia");
        addModel("periodoLabel", semana ? "Semana" : "Dia");
        addModel("data", base.toString());
        addModel("hoje", LocalDate.now().toString());
        addModel("dataAnterior", (semana ? inicioDia.minusWeeks(1) : base.minusDays(1)).toString());
        addModel("dataProxima", (semana ? inicioDia.plusWeeks(1) : base.plusDays(1)).toString());
        addModel("inicioLabel", inicioDia.format(DIA_MES));
        addModel("fimLabel", inicioDia.plusDays(semana ? 6 : 0).format(DIA_MES));
        addModel("total", Integer.valueOf(sessoes.size()));
    }

    private static LocalDate parseData(String valor) {
        if (valor == null || valor.isBlank()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(valor.trim());
        } catch (RuntimeException ex) {
            return LocalDate.now();
        }
    }

    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "sessao:atender" };
    }
}
