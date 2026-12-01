package rastreia.lti.web.models.records;

import java.util.List;

public record CargaRequest(
        Long idCliente,
        String idLti,
        String origem,
        String destinoFinal,
        Double pesoTotal,
        String localidade,
        String proximaParada,
        List<String> numerosInvoice,
        List<String> numerosNfe,
        List<String> numerosPo,
        List<EtapaDTO> etapas

) {

}
