package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;
import com.gilbertoca.fisio.service.SessaoService;
import java.util.List;
import java.util.Map;
import org.apache.click.Context;
import org.apache.click.control.ActionLink;
import org.apache.click.control.AbstractLink;
import org.apache.click.control.Column;
import org.apache.click.control.Form;
import org.apache.click.control.Option;
import org.apache.click.control.PageLink;
import org.apache.click.control.Select;
import org.apache.click.control.Table;
import org.apache.click.control.TablePaginator;
import org.apache.click.dataprovider.DataProvider;
import org.apache.click.extras.control.LinkDecorator;
import org.apache.click.util.HtmlStringBuffer;

/**
 * Agenda: TODOS os registros de sessão (atual e futura), ordenados pela última
 * inserção — as recém-agendadas aparecem no topo — com o grafo rico (cliente,
 * profissional, modalidade) carregado via Sql2o. Filtros em todas as colunas de
 * dados (data/hora, cliente, profissional, modalidade, tipo e situação),
 * encaminhados ao service
 * (sessaoService.listarAgendaFiltrada(table.getFilters())).
 *
 * Coluna de ações via LinkDecorator (click-extras), dirigida pela situação da
 * sessão: Editar somente para a fila e Excluir (desfazer agendamento) somente
 * para AGENDADA. Atender NÃO está nesta tela — a recepção organiza o
 * agendamento; o acesso à sala de atendimento fica na lista do profissional
 * (SessaoAtendimentoViewPage). Links não aplicáveis à linha são desativados via
 * AbstractLink.setDisabled (renderizam <span class="disabled">) — ver
 * aplicavel().
 */
public class SessaoViewPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    private final SessaoService sessaoService = new SessaoService();
    private Form form = new Form("formTable");
    private Table table = new Table("table");
    private PageLink editLink = new PageLink("edit", "Editar", SessaoEditPage.class);
    /**
     * Desfaz o agendamento (erro de entrada da recepção): só sessão AGENDADA.
     */
    private ActionLink deleteLink = new ActionLink("delete", "Excluir", this, "onDelete");

    public SessaoViewPage() {
        form.setNoLayout(true);
        table.setShowBanner(true);
        table.setSortable(true);
        table.setPaginator(new TablePaginator(table));

        Column inicioCol = new Column("dataHoraInicio", "Data Hora Início");
        // dataHoraInicio é LocalDateTime (java.time): suportado pelo
        // Column.setFormat desde o CLK-64 (render via DateTimeFormatter,
        // extraindo o padrão do estilo "{0,date,...}") — disponível no
        // artefato 2.8.1-SNAPSHOT consumido agora. Comportamento default
        // do Click no lugar do Decorator manual.
        inicioCol.setFormat("{0,date,dd/MM/yyyy HH:mm}");
        inicioCol.setSortable(true);
        inicioCol.setFilterBy("inicio");
        table.addColumn(inicioCol);

        Column clienteCol = comLinkCliente(new Column("cliente.nome", "Cliente"));
        clienteCol.setFilterBy("cliente.nome");
        table.addColumn(clienteCol);

        Column profissionalCol = comLinkProfissional(new Column("profissional.nome", "Profissional"));
        profissionalCol.setFilterBy("profissional.nome");
        table.addColumn(profissionalCol);

        Column modalidadeCol = new Column("modalidade.nome", "Modalidade");
        modalidadeCol.setFilterBy("modalidade.nome");
        table.addColumn(modalidadeCol);

        // Plano de tratamento do ciclo (vazio = sessão avulsa). O filtro usa
        // a mesma chave que o service lê em listarAgendaFiltrada.
        Column planoCol = new Column("plano.titulo", "Plano");
        planoCol.setFilterBy("plano.titulo");
        table.addColumn(planoCol);

        Select tipoSelect = new Select();
        tipoSelect.add(new Option("", "Todos"));
        for (SessaoTipo tipo : SessaoTipo.values()) {
            tipoSelect.add(new Option(tipo.name(), tipo.toString()));
        }
        Column tipoCol = new Column("sessaoTipo", "Tipo");
        // Mantém setFilterBy("tipo") porque o nome da propriedade na linha é "sessaoTipo",
        // enquanto a chave esperada por SessaoService.listarAgendaFiltrada é "tipo".
        tipoCol.setFilterBy("tipo");
        tipoCol.setFilterField(tipoSelect);
        table.addColumn(tipoCol);

        Select situacaoSelect = new Select();
        situacaoSelect.add(new Option("", "Todas"));
        for (SessaoSituacao situacao : SessaoSituacao.values()) {
            situacaoSelect.add(new Option(situacao.name(), situacao.toString()));
        }
        Column situacaoCol = new Column("situacao", "Situação");
        // Como o nome da coluna já é "situacao", setFilterField define filterBy = "situacao" automaticamente.
        situacaoCol.setFilterField(situacaoSelect);
        table.addColumn(situacaoCol);

        Column actionsCol = new Column("actions", "Ações");
        // Sem propriedade "actions" no Sessao: ordenar por esta coluna estouraria
        // no PropertyService (propriedade inexistente). Padrão do EditTable
        // canônico do Click: coluna de ações nunca é ordenável.
        actionsCol.setSortable(false);
        AbstractLink[] links = new AbstractLink[]{editLink, deleteLink};
        // Mesma mecânica de SessaoAtendimentoViewPage: o LinkDecorator
        // reutiliza as MESMAS instâncias de link em todas as linhas, então o
        // estado por linha é aplicado em renderActionLinks — setDisabled é o
        // mecanismo nativo do AbstractLink (desativado renderiza
        // <span class="disabled">, sem href e sem o onclick do modal de
        // exclusão); ativo segue pelo initLink/renderActionLink do pai.
        actionsCol.setDecorator(new LinkDecorator(table, links, "id") {
            @Override
            public String renderActionLinks(Object row, Context context) {
                Sessao linha = (Sessao) row;
                SessaoSituacao situacao = linha.getSituacao();
                HtmlStringBuffer buffer = new HtmlStringBuffer();
                boolean primeiro = true;
                for (AbstractLink link : linksArray) {
                    if (!primeiro) {
                        buffer.append(getLinkSeparator());
                    }
                    link.setDisabled(!aplicavel(link, situacao));
                    initLink(link, context, linha.getId());
                    renderActionLink(buffer, link, context, row, linha.getId());
                    primeiro = false;
                }
                return buffer.toString();
            }
        });
        table.addColumn(actionsCol);

        // The delete link opens the Bahunya modal. The href Click rendered
        // is preserved on the link and copied to the modal's confirm
        // anchor at click time.
        deleteLink.setAttribute("onclick", "return onDeleteClick(this);");

        // Ações como ícone (Bahunya não tem conjunto de ícones; assets são
        // nossos): AbstractLink em modo "só imagem" — <img> + tooltip nativo
        // pelo title. Desativado continua <span class="disabled"> com o
        // ícone atenuado (opacidade via app.css).
        editLink.setImageSrc("/assets/images/editar.svg");
        editLink.setTitle("Editar");
        deleteLink.setImageSrc("/assets/images/excluir.svg");
        deleteLink.setTitle("Excluir");

        table.setDataProvider(new DataProvider<Sessao>() {
            @Override
            public List<Sessao> getData() {
                Map<String, String> filters = table.getFilters();
                return sessaoService.listarAgendaFiltrada(filters);
            }
        });

        form.add(table);
        addControl(editLink);
        addControl(deleteLink);
        addControl(form);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Agenda do Dia");
    }

    /**
     * Ação disponível na linha, dirigida pela situação da sessão — mesma
     * máquina de estados do agregado (SessaoSituacao) e dos guards do
     * SessaoService. Papel da recepção: mexer no agendamento ANTES do
     * atendimento existir; histórico é imutável.
     * <ul>
     * <li><b>Editar</b>: somente a fila (AGENDADA/CONFIRMADA) — agendamento
     * ainda sem atendimento.</li>
     * <li><b>Excluir</b> (desfazer agendamento): somente AGENDADA — mesmo guard
     * de SessaoService.delete; CONFIRMADA não é apagável.</li>
     * </ul>
     * EM_ANDAMENTO e terminais ficam com as duas ações desativadas: a sala
     * governa o atendimento, e o histórico não é editável.
     */
    private boolean aplicavel(AbstractLink link, SessaoSituacao situacao) {
        boolean fila = situacao == SessaoSituacao.AGENDADA
                || situacao == SessaoSituacao.CONFIRMADA;
        if (link == editLink) {
            return fila;
        }
        if (link == deleteLink) {
            // Estado da linha E permissão: sem sessao:excluir, o Excluir
            // fica desabilitado para todas as linhas (cinza, sem href).
            return situacao == SessaoSituacao.AGENDADA && temPermissao("sessao:excluir");
        }
        return false;
    }

    /**
     * Invoked by the ActionLink after the user confirms the modal.
     */
    public boolean onDelete() {
        // Enforca-se no servidor: ocultar/desabilitar o link não protege
        // contra URL forjada (actionLink=delete).
        if (!temPermissao("sessao:excluir")) {
            avisar("Você não tem permissão para excluir agendamentos.");
            setRedirect(SessaoViewPage.class);
            return false;
        }
        Integer id = deleteLink.getValueInteger();
        if (id == null) {
            return false;
        }
        try {
            sessaoService.delete(id);
            // PRG + flash de sessão: a mensagem de êxito sobrevive ao
            // redirect e é exibida uma única vez (o F5 não repete nem a
            // exclusão nem a mensagem).
            avisarExclusaoConcluida();
            setRedirect(SessaoViewPage.class);
        } catch (IllegalStateException ex) {
            // Histórico (EM_ANDAMENTO/REALIZADA/FALTOU/CANCELADA) não é
            // apagável: avisa via flash e volta à agenda (PRG), em vez de
            // estourar a error page.
            avisar(ex.getMessage());
            setRedirect(SessaoViewPage.class);
        }
        return false;
    }

    @Override
    protected String getMensagemExclusao() {
        return "Agendamento excluído com êxito.";
    }

    /**
     * Permissões exigidas (AuthenticatedPage, any-of) — Fase 3: o gate de
     * acesso à página segue a matriz de permissões do módulo de segurança.
     */
    @Override
    protected String[] permissoesExigidas() {
        return new String[]{"sessao:visualizar"};
    }
}
