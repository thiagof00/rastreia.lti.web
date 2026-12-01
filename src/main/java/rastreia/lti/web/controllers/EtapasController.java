package rastreia.lti.web.controllers;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.Invoice;
import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.Nfe;
import rastreia.lti.web.models.Po;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;

@Controller
public class EtapasController {

    public record LinhaEtapa(
            Carga carga,
            EtapaTransporte atual,
            List<String> rota,
            List<String> invoices,
            List<String> pos,
            List<String> notas) {

        public String nomeMotorista() {
            if (atual == null || atual.getMotorista() == null) {
                return null;
            }
            Motorista m = atual.getMotorista();
            return (Objects.toString(m.getNome(), "") + " " + Objects.toString(m.getSobrenome(), "")).trim();
        }

        public String iniciais() {
            if (atual == null || atual.getMotorista() == null) {
                return "";
            }
            Motorista m = atual.getMotorista();
            return (inicial(m.getNome()) + inicial(m.getSobrenome())).toUpperCase();
        }

        private static String inicial(String texto) {
            return texto == null || texto.isBlank() ? "" : texto.substring(0, 1);
        }
    }

    @Autowired
    CargaRepository cargaRepository;
    @Autowired
    EtapaTransporteRepository etapaTransporteRepository;

    @GetMapping("/etapas")
    public ModelAndView index(@RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "") String busca, @RequestParam(required = false) Status_transporte status, @RequestParam(required = false) Long cargaId) {
        int numeroPagina = Math.max(1, pagina);

        busca = busca.strip();
        boolean filtrado = !busca.isEmpty() || status != null || cargaId != null;
        PageRequest paginacao = PageRequest.of(numeroPagina - 1, 10, Sort.by(Sort.Direction.DESC, "id"));
        Page<Carga> cargas = filtrado
                ? cargaRepository.buscarNaListagem(busca, status, cargaId, paginacao)
                : cargaRepository.findAll(paginacao);

        int ultimaPagina = Math.max(1, cargas.getTotalPages());

        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/etapas?pagina=" + ultimaPagina)
                    .addObject("busca", busca).addObject("status", status).addObject("cargaId", cargaId);
        }

        List<Long> ids = cargas.getContent().stream().map(Carga::getId).toList();

        Map<Long, List<EtapaTransporte>> etapasPorCarga = etapaTransporteRepository
                .findByCargaIdInOrderByIdAsc(ids)
                .stream()
                .collect(Collectors.groupingBy(e -> e.getCarga().getId()));

        List<LinhaEtapa> linhas = cargas.getContent().stream().map(c -> {
            List<EtapaTransporte> etapas = etapasPorCarga.getOrDefault(c.getId(), List.of());
            EtapaTransporte atual = etapas.isEmpty() ? null : etapas.get(etapas.size() - 1);
            List<String> rota = etapas.stream()
                    .map(EtapaTransporte::getUltima_localidade)
                    .filter(l -> l != null && !l.isBlank())
                    .toList();
            return new LinhaEtapa(
                    c,
                    atual,
                    rota,
                    c.getInvoices().stream().sorted(Comparator.comparing(Invoice::getId)).map(Invoice::getNumero)
                            .toList(),
                    c.getPos().stream().sorted(Comparator.comparing(Po::getId)).map(Po::getNumero).toList(),
                    c.getNotas().stream().sorted(Comparator.comparing(Nfe::getId)).map(Nfe::getNumero).toList());
        }).toList();

        ModelAndView mv = new ModelAndView("etapas/index");
        mv.addObject("busca", busca);
        mv.addObject("statusSelecionado", status);
        mv.addObject("cargaId", cargaId);
        mv.addObject("paginaAtiva", "etapas");
        mv.addObject("linhas", linhas);
        mv.addObject("totalEtapas", etapaTransporteRepository.count());
        mv.addObject("emTransito", etapaTransporteRepository.countByCargaStatus(Status_transporte.EM_ANDAMENTO));
        mv.addObject("concluidas", etapaTransporteRepository.countByCargaStatus(Status_transporte.ENTREGUE));
        mv.addObject("totalCargas", cargas.getTotalElements());
        mv.addObject("paginaCargas", cargas);
        mv.addObject("numeroPagina", numeroPagina);
        mv.addObject("primeiroRegistro", cargas.isEmpty() ? 0 : cargas.getPageable().getOffset() + 1);
        mv.addObject("ultimoRegistro", cargas.getPageable().getOffset() + cargas.getNumberOfElements());

        return mv;
    }
}