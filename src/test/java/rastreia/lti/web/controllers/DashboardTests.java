package rastreia.lti.web.controllers;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import jakarta.servlet.http.Cookie;
import rastreia.lti.web.interceptor.AutenticacaoInterceptor;
import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.Cliente;
import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.Invoice;
import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.Nfe;
import rastreia.lti.web.models.Po;
import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.enums.Status_motorista;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;
import rastreia.lti.web.repository.MotoristaRepository;
import rastreia.lti.web.service.AutenticacaoService;

class DashboardTests {

    private final CargaRepository cargas = mock(CargaRepository.class);
    private final EtapaTransporteRepository etapas = mock(EtapaTransporteRepository.class);
    private final MotoristaRepository motoristas = mock(MotoristaRepository.class);
    private final AutenticacaoService autenticacao = mock(AutenticacaoService.class);
    private final Cookie sessao = new Cookie(AutenticacaoInterceptor.NOME_COOKIE, "sessao");
    private MockMvc mvc;

    @BeforeEach
    void configurarMvc() {
        var templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        templates.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        mvc = MockMvcBuilders.standaloneSetup(new GeralController(autenticacao, null, cargas, etapas, motoristas),
                new CargaController())
                .addInterceptors(new AutenticacaoInterceptor(autenticacao))
                .setViewResolvers(views)
                .build();
    }

    @Test
    void dashboardRenderizaDadosConsultadosComFiltros() throws Exception {
        var admin = new Usuario();
        admin.setNome("Admin");
        admin.setTipo_usuario(TipoUsuario.ADMIN);
        when(autenticacao.validar(sessao.getValue())).thenReturn(admin);

        var carga = criarCarga();
        var motorista = new Motorista();
        motorista.setNome("Ana Teste");
        motorista.setStatus(Status_motorista.EM_VIAGEM);
        var etapa = new EtapaTransporte();
        etapa.setCarga(carga);
        etapa.setMotorista(motorista);
        etapa.setProx_parada("Parada de teste");

        when(cargas.count()).thenReturn(37L);
        when(cargas.countByStatus(Status_transporte.EM_ANDAMENTO)).thenReturn(8L);
        when(cargas.countByStatus(Status_transporte.ENTREGUE)).thenReturn(13L);
        when(cargas.listarOrigens()).thenReturn(List.of("Santos"));
        when(cargas.buscarRecentes(Status_transporte.EM_ANDAMENTO, "Santos", PageRequest.of(0, 5)))
                .thenReturn(List.of(carga));
        when(etapas.findTop4ByOrderByIdDesc()).thenReturn(List.of(etapa));
        when(motoristas.findAllByAtivo(true, PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "id"))))
                .thenReturn(new PageImpl<>(List.of(motorista)));

        mvc.perform(get("/dashboard").param("status", "EM_ANDAMENTO").param("origem", "Santos").cookie(sessao))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCargas", 37L))
                .andExpect(model().attribute("totalEmTransito", 8L))
                .andExpect(model().attribute("totalConcluidas", 13L))
                .andExpect(content().string(containsString("CARGA-TESTE")))
                .andExpect(content().string(containsString("INV-TESTE")))
                .andExpect(content().string(containsString("Ana Teste")))
                .andExpect(content().string(containsString("Parada de teste")));
    }

    @Test
    void clienteAcessaSomenteSuasCargasMesmoComIdDeOutroClienteNaUrl() throws Exception {
        var cliente = new Cliente();
        cliente.setId(42L);
        var usuario = mock(Usuario.class);
        when(usuario.getNome()).thenReturn("Cliente");
        when(usuario.getTipo_usuario()).thenReturn(TipoUsuario.CLIENTE);
        when(usuario.getCliente()).thenReturn(cliente);
        when(autenticacao.validar(sessao.getValue())).thenReturn(usuario);
        var paginacao = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        var carga = criarCarga();
        var nota = new Nfe("NFE-TESTE");
        nota.setSerie("001");
        carga.getNotas().add(nota);
        carga.getPos().add(new Po("PO-TESTE"));
        var etapa = new EtapaTransporte();
        etapa.setCarga(carga);
        etapa.setUltima_localidade("Localidade da etapa");
        etapa.setProx_parada("Próxima parada da etapa");
        etapa.setObservacoes("Observação da etapa");
        var cargaSemEtapas = new Carga();
        cargaSemEtapas.setId(2L);
        when(cargas.findAllCargasByClienteId(42L, paginacao))
                .thenReturn(new PageImpl<>(List.of(carga, cargaSemEtapas), paginacao, 11));
        when(cargas.countByClienteIdAndStatus(42L, Status_transporte.EM_ANDAMENTO)).thenReturn(4L);
        when(cargas.countByClienteIdAndStatus(42L, Status_transporte.ENTREGUE)).thenReturn(7L);
        when(etapas.findByCargaIdInOrderByIdAsc(List.of(1L, 2L))).thenReturn(List.of(etapa));

        mvc.perform(get("/dashboard").cookie(sessao))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/minhas-cargas"));
        mvc.perform(get("/cargas").cookie(sessao))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/minhas-cargas"));
        mvc.perform(post("/cargas/99/etapas").cookie(sessao))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/minhas-cargas"));
        mvc.perform(get("/minhas-cargas").param("clienteId", "99").cookie(sessao))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCargas", 11L))
                .andExpect(model().attribute("totalEmTransito", 4L))
                .andExpect(model().attribute("totalConcluidas", 7L))
                .andExpect(content().string(containsString("data-modal-id=\"modal-carga-1\"")))
                .andExpect(content().string(containsString("id=\"modal-carga-1\"")))
                .andExpect(content().string(containsString("CARGA-TESTE")))
                .andExpect(content().string(containsString("INV-TESTE")))
                .andExpect(content().string(containsString("NFE-TESTE (série 001)")))
                .andExpect(content().string(containsString("PO-TESTE")))
                .andExpect(content().string(containsString("Localidade da etapa")))
                .andExpect(content().string(containsString("Próxima parada da etapa")))
                .andExpect(content().string(containsString("Observação da etapa")))
                .andExpect(content().string(containsString("Nenhuma etapa cadastrada")))
                .andExpect(content().string(containsString("/minhas-cargas?pagina=2")))
                .andExpect(content().string(not(containsString("href=\"/dashboard\""))));
        verify(cargas).findAllCargasByClienteId(42L, paginacao);
    }

    @Test
    void clienteSemVinculoVeListaVazia() throws Exception {
        var usuario = new Usuario();
        usuario.setId(7L);
        usuario.setNome("Cliente");
        usuario.setTipo_usuario(TipoUsuario.CLIENTE);
        when(autenticacao.validar(sessao.getValue())).thenReturn(usuario);
        var paginacao = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        when(cargas.findByClienteUsuarioId(7L, paginacao)).thenReturn(Page.empty(paginacao));

        mvc.perform(get("/minhas-cargas").cookie(sessao))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nenhuma carga vinculada ao seu cliente.")));
        verify(cargas).findByClienteUsuarioId(7L, paginacao);
    }

    private Carga criarCarga() {
        var carga = new Carga();
        carga.setId(1L);
        carga.setId_lti("CARGA-TESTE");
        carga.setOrigem("Santos");
        carga.setStatus(Status_transporte.EM_ANDAMENTO);
        carga.getInvoices().add(new Invoice("INV-TESTE"));
        return carga;
    }
}
