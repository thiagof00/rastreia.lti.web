package rastreia.lti.web.models.records;

import java.util.List;

public record SolicitacaoCargaRequest(
        String origem,
        String destinoFinal,
        List<String> numerosNfe,
        List<String> numerosPo,
        List<String> numerosInvoice) {
}
