package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Modalidade;
import com.gilbertoca.fisio.model.Procedimento;
import com.gilbertoca.fisio.model.enums.ProcedimentoSituacao;
import com.gilbertoca.fisio.service.ModalidadeService;
import com.gilbertoca.fisio.service.ProcedimentoService;
import java.util.List;
import java.util.Map;
import org.apache.click.control.AbstractLink;
import org.apache.click.control.ActionLink;
import org.apache.click.control.Column;
import org.apache.click.control.Form;
import org.apache.click.control.Option;
import org.apache.click.control.PageLink;
import org.apache.click.control.Select;
import org.apache.click.control.Table;
import org.apache.click.control.TablePaginator;
import org.apache.click.dataprovider.DataProvider;
import org.apache.click.extras.control.LinkDecorator;

/**
 * Catálogo de procedimentos: listagem com filtros por nome, código RBPF/TUSS
 * e modalidade, encaminhados ao service
 * (procedimentoService.getAllFiltrado(...) — padrão das listagens). Delete com
 * guard: procedimento usado em roteiro clínico é histórico do atendimento e
 * não sai do catálogo — o service bloqueia (IllegalStateException) e a página
 * avisa em $mensagem, sem error page.
 */
public class ProcedimentoViewPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    private final ProcedimentoService procedimentoService = new ProcedimentoService();
    private final ModalidadeService modalidadeService = new ModalidadeService();
    private Form form = new Form("formTable");
    private Table table = new Table("table");
    private PageLink editLink = new PageLink("edit", "Editar", ProcedimentoEditPage.class);
    private ActionLink deleteLink = new ActionLink("delete", "Excluir", this, "onDelete");

    public ProcedimentoViewPage() {
        form.setNoLayout(true);
        table.setShowBanner(true);
        table.setSortable(true);
        table.setPaginator(new TablePaginator(table));

        Column nomeCol = new Column("nome", "Nome");
        nomeCol.setSortable(true);
        nomeCol.setFilterBy("nome");
        table.addColumn(nomeCol);

        Column codigoCol = new Column("codigoTuss", "Código RBPF/TUSS");
        codigoCol.setFilterBy("codigo");
        table.addColumn(codigoCol);

        Column modalidadeCol = new Column("modalidade.nome", "Modalidade");
        Select modalidadeSelect = new Select();
        modalidadeSelect.add(new Option("", "Todas"));
        for (Modalidade modalidade : modalidadeService.getAllLikeNome(null)) {
            modalidadeSelect.add(new Option(modalidade.getNome(), modalidade.getNome()));
        }
        modalidadeCol.setFilterField(modalidadeSelect);
        table.addColumn(modalidadeCol);

        Column situacaoCol = new Column("situacao", "Situação");
        Select situacaoSelect = new Select();
        situacaoSelect.add(new Option("", "Todas"));
        for (ProcedimentoSituacao situacao : ProcedimentoSituacao.values()) {
            situacaoSelect.add(new Option(situacao.name(), situacao.toString()));
        }
        situacaoCol.setFilterField(situacaoSelect);
        table.addColumn(situacaoCol);

        Column actionsCol = new Column("actions", "Ações");
        // Sem propriedade "actions": ordenar por esta coluna estouraria no
        // PropertyService. Padrão do EditTable canônico: ações nunca ordenável.
        actionsCol.setSortable(false);
        AbstractLink[] links = new AbstractLink[] { editLink, deleteLink };
        actionsCol.setDecorator(new LinkDecorator(table, links, "id"));
        table.addColumn(actionsCol);

        deleteLink.setAttribute("onclick", "return onDeleteClick(this);");

        // Ações como ícone + tooltip nativo (title) — modo "só imagem" do
        // AbstractLink; asset nosso em assets/images.
        editLink.setImageSrc("/assets/images/editar.svg");
        editLink.setTitle("Editar");
        deleteLink.setImageSrc("/assets/images/excluir.svg");
        deleteLink.setTitle("Excluir");

        table.setDataProvider(new DataProvider<Procedimento>() {
            @Override
            public List<Procedimento> getData() {
                Map<String, String> filters = table.getFilters();
                return procedimentoService.getAllFiltrado(
                        filters.get("nome"),
                        filters.get("codigo"),
                        filters.get("modalidade.nome"),
                        filters.get("situacao"));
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
        addModel("title", "Procedimentos");

        // Sem procedimento:excluir: a ação sai da coluna (o guard do onDelete
        // continua no servidor — a UI é só a porta de entrada).
        if (!temPermissao("procedimento:excluir")) {
            removeControl(deleteLink);
            Column colAcoes = table.getColumn("actions");
            colAcoes.setDecorator(new LinkDecorator(table, new AbstractLink[] { editLink }, "id"));
        }
    }

    /** Invoked by the ActionLink after the user confirms the modal. */
    public boolean onDelete() {
        // Enforca-se no servidor: ocultar o link não protege contra URL
        // forjada (actionLink=delete&value=...).
        if (!temPermissao("procedimento:excluir")) {
            avisar("Você não tem permissão para excluir registros.");
            setRedirect(ProcedimentoViewPage.class);
            return false;
        }
        Integer id = deleteLink.getValueInteger();
        if (id == null) {
            return false;
        }
        try {
            procedimentoService.delete(id);
            // PRG + flash de sessão: a mensagem de êxito sobrevive ao
            // redirect e é exibida uma única vez (o F5 não repete nem a
            // exclusão nem a mensagem).
            avisarExclusaoConcluida();
            setRedirect(ProcedimentoViewPage.class);
        } catch (IllegalStateException ex) {
            // Procedimento já usado em roteiros: histórico do atendimento não
            // é apagável — avisa via flash e volta à listagem (PRG), em vez
            // de estourar a error page.
            avisar(ex.getMessage());
            setRedirect(ProcedimentoViewPage.class);
        }
        return false;
    }

    @Override
    protected String getMensagemExclusao() {
        return "Procedimento excluído com êxito.";
    }

    /**
     * Permissões exigidas (AuthenticatedPage, any-of) — Fase 3: o gate de
     * acesso à página segue a matriz de permissões do módulo de segurança.
     */
    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "procedimento:visualizar" };
    }
}
