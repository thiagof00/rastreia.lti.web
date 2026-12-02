(() => {
    const filtros = document.getElementById('transporte-filtros');
    const previa = document.getElementById('transporte-previa');
    const form = document.getElementById('transporte-form');
    const erro = document.getElementById('transporte-erro');
    const gerar = form.querySelector('[type="submit"]');
    const campos = form.elements;
    const porTransporte = new Set(['timeline', 'documentacao']);
    const coresStatus = new Map([
        ['aberto', 'blue'],
        ['em_andamento', 'amber'],
        ['entregue', 'green'],
        ['cancelado', 'red']
    ]);
    let cartaoAtual;
    let gerando = false;
    let clientesCarregados = false;
    let carregandoClientes = false;

    async function abrirFiltros(cartao) {
        if (gerando) return;
        if (cartaoAtual !== cartao) {
            form.reset();
            campos.periodo.dispatchEvent(new Event('change'));
        }
        cartaoAtual = cartao;
        const tipo = cartao.dataset.transporte;
        const porCliente = tipo === 'cliente';
        const exigeTransporte = porTransporte.has(tipo);
        campos.periodo.querySelector('[value="mes"]').hidden = !porCliente;
        for (const nome of ['cliente', 'status', 'origem', 'destino']) {
            campos[nome].closest('label').hidden = !porCliente;
            campos[nome].disabled = !porCliente;
        }
        const explicacaoPeriodo = form.querySelector('[data-explicacao-periodo]');
        explicacaoPeriodo.textContent = ['produtividade', 'utilizacao'].includes(tipo)
            ? 'O período considera a data de criação da etapa.'
            : 'O período considera a data de criação do transporte.';
        form.querySelector('.fields-grid').hidden = exigeTransporte;
        explicacaoPeriodo.hidden = exigeTransporte;
        const aceitaTransporte = porCliente || exigeTransporte;
        campos.transporteId.closest('label').hidden = !aceitaTransporte;
        campos.transporteId.disabled = !aceitaTransporte;
        campos.transporteId.required = exigeTransporte;
        gerar.textContent = porCliente ? 'Gerar relatório' : 'Consultar';
        gerar.disabled = porCliente && !clientesCarregados;
        filtros.querySelector('h2').textContent = cartao.querySelector('h3').textContent;
        erro.textContent = '';
        filtros.showModal();
        if (aceitaTransporte) campos.transporteId.focus();
        if (!porCliente || clientesCarregados || carregandoClientes) return;
        carregandoClientes = true;
        try {
            const resposta = await fetch(form.action + '/clientes');
            if (!resposta.ok) throw new Error();
            for (const cliente of await resposta.json()) {
                campos.cliente.add(new Option(cliente.nome, cliente.id));
            }
            clientesCarregados = true;
            if (!gerando) gerar.disabled = false;
        } catch {
            if (cartaoAtual === cartao) {
                erro.textContent = 'Não foi possível carregar os clientes. Feche a janela e tente novamente.';
            }
        } finally {
            carregandoClientes = false;
        }
    }

    campos.periodo.addEventListener('change', () => {
        for (const [nome, mostrar] of [
            ['mes', campos.periodo.value === 'mes'],
            ['inicio', campos.periodo.value === 'intervalo'],
            ['fim', campos.periodo.value === 'intervalo']
        ]) {
            campos[nome].closest('label').hidden = !mostrar;
            campos[nome].disabled = !mostrar;
            campos[nome].required = mostrar;
        }
    });

    for (const janela of [filtros, previa]) {
        janela.querySelector('[data-fechar]').addEventListener('click', () => janela.close());
    }

    form.addEventListener('submit', async evento => {
        evento.preventDefault();
        erro.textContent = '';
        const dados = new FormData(form);
        const tipo = cartaoAtual.dataset.transporte;
        const porCliente = tipo === 'cliente';
        const exigeTransporte = porTransporte.has(tipo);
        const dataBr = valor => valor.split('-').reverse().join('/');
        if (dados.get('periodo') === 'intervalo' && dados.get('fim') < dados.get('inicio')) {
            erro.textContent = 'A data final deve ser igual ou posterior à inicial.';
            return;
        }
        const periodo = {
            todo: 'Todo o período',
            mes: dados.get('mes') ? dataBr(dados.get('mes')) : '',
            intervalo: dados.get('inicio') ? dataBr(dados.get('inicio')) + ' a ' + dataBr(dados.get('fim')) : ''
        }[dados.get('periodo')];
        const resumo = exigeTransporte ? 'Transporte #' + dados.get('transporteId')
            : porCliente ? [
                dados.get('transporteId') ? 'Transporte #' + dados.get('transporteId') : null,
                campos.cliente.selectedOptions[0].text,
                periodo,
                'Status: ' + campos.status.selectedOptions[0].text,
                'Origem: ' + (campos.origem.value.trim() || 'Todas'),
                'Destino: ' + (campos.destino.value.trim() || 'Todos')
            ].filter(Boolean).join(' · ') : periodo;

        gerando = true;
        gerar.disabled = true;
        const mensagemCartao = cartaoAtual.querySelector('[data-transporte-total]');
        try {
            const parametros = new URLSearchParams();
            let endereco = form.action;
            if (porCliente) {
                for (const [nome, valor] of dados) {
                    if (nome !== 'transporteId' || valor) parametros.set(nome, valor);
                }
            } else {
                endereco += '/tabelas/' + tipo;
                if (exigeTransporte) {
                    parametros.set('transporteId', dados.get('transporteId'));
                } else if (dados.get('periodo') === 'intervalo') {
                    parametros.set('inicio', dados.get('inicio'));
                    parametros.set('fim', dados.get('fim'));
                }
            }
            const resposta = await fetch(endereco + '?' + parametros);
            if (resposta.status === 403) {
                erro.textContent = 'Seu perfil não tem permissão para esta consulta.';
                return;
            }
            if (exigeTransporte && resposta.status === 404) {
                erro.textContent = 'Transporte não encontrado. Confira o ID informado.';
                return;
            }
            if (!resposta.ok) throw new Error();
            const payload = await resposta.json();
            const transportes = porCliente ? payload : payload.linhas;
            const unidade = porCliente ? 'transporte(s)' : 'registro(s)';
            const total = transportes.length ? transportes.length + ' ' + unidade : 'Nenhum resultado encontrado';
            mensagemCartao.textContent = total;
            filtros.close();
            abrirPrevia(cartaoAtual, transportes, resumo, total, porCliente ? null : payload.colunas);
        } catch {
            erro.textContent = 'Não foi possível concluir a consulta. Tente novamente.';
        } finally {
            gerando = false;
            gerar.disabled = false;
        }
    });

    function abrirPrevia(cartao, transportes, resumo, total, colunas) {
        const tipo = cartao.dataset.transporte;
        previa.querySelector('[data-colunas-transportes]').hidden = Boolean(colunas);
        const cabecalho = previa.querySelector('[data-colunas-tabela]');
        cabecalho.hidden = !colunas;
        cabecalho.replaceChildren();
        for (const coluna of colunas ?? []) {
            const celula = document.createElement('th');
            celula.scope = 'col';
            celula.textContent = coluna;
            cabecalho.append(celula);
        }
        const linhas = document.getElementById('transporte-linhas');
        linhas.replaceChildren();
        for (const transporte of transportes) {
            const linha = linhas.insertRow();
            const valores = colunas ? transporte
                : [transporte.id, transporte.lti, transporte.cliente, transporte.criadoEm,
                    transporte.origem, transporte.destino, transporte.peso, transporte.status];
            valores.forEach((valor, indice) => {
                const celula = linha.insertCell();
                const colunaStatus = (tipo === 'status' && indice === 0) || (!colunas && indice === 7);
                if (colunaStatus) {
                    const status = document.createElement('span');
                    status.className = 'badge badge-' + (coresStatus.get(valor) ?? 'gray');
                    status.textContent = nomeStatus(valor) ?? '—';
                    celula.append(status);
                } else {
                    celula.textContent = valor ?? '—';
                }
            });
        }
        document.getElementById('transporte-quantidade').textContent = total;
        renderizarVisualizacao(tipo, transportes);
        document.getElementById('transporte-resumo').textContent = resumo;
        document.getElementById('transporte-aviso-impressao').textContent = '';
        previa.querySelector('h2').textContent = cartao.querySelector('h3').textContent;
        previa.showModal();
    }

    function nomeStatus(status) {
        return [...campos.status.options].find(opcao => opcao.value === status)?.text ?? status;
    }

    function renderizarVisualizacao(tipo, registros) {
        const area = document.getElementById('transporte-visualizacao');
        area.replaceChildren();
        if (!registros.length) return;

        if (tipo === 'timeline') {
            const painel = document.createElement('div');
            painel.className = 'transporte-timeline-painel';
            const lista = document.createElement('ol');
            lista.className = 'transporte-timeline';
            for (const [data, observacoes, motorista, caminhao, carreta] of registros) {
                const etapa = document.createElement('li');
                const titulo = document.createElement('strong');
                titulo.textContent = data ?? 'Data indisponível';
                const texto = document.createElement('p');
                texto.textContent = observacoes || 'Sem observações';
                const detalhes = document.createElement('small');
                detalhes.textContent = [
                    motorista && 'Motorista: ' + motorista,
                    caminhao && 'Caminhão: ' + caminhao,
                    carreta && 'Carreta: ' + carreta
                ].filter(Boolean).join(' · ');
                etapa.append(titulo, texto, detalhes);
                lista.append(etapa);
            }
            painel.append(lista, criarGraficoTimeline(registros));
            area.append(painel);
            return;
        }

        const numero = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 });
        if (tipo === 'status') {
            const total = registros.reduce((soma, [, quantidade]) => soma + Number(quantidade), 0);
            if (total === 0) return;
            const legenda = document.createElement('ul');
            legenda.className = 'transporte-legenda';
            const setores = [];
            let inicio = 0;
            registros.forEach(([status, quantidade]) => {
                const percentual = Number(quantidade) / total * 100;
                const cor = 'var(--' + (coresStatus.get(status) ?? 'gray') + '-600)';
                setores.push(cor + ' ' + inicio + '% ' + (inicio + percentual) + '%');
                inicio += percentual;
                const item = document.createElement('li');
                item.style.borderInlineStartColor = cor;
                const nome = nomeStatus(status);
                item.textContent = nome + ' · ' + numero.format(quantidade) + ' (' + numero.format(percentual) + '%)';
                legenda.append(item);
            });
            const pizza = document.createElement('div');
            pizza.className = 'transporte-pizza';
            pizza.style.backgroundImage = 'conic-gradient(' + setores.join(', ') + ')';
            pizza.setAttribute('aria-hidden', 'true');
            area.append(pizza, legenda);
            return;
        }

        if (tipo === 'produtividade') {
            renderizarProdutividade(area, registros, numero);
            return;
        }
        if (tipo !== 'utilizacao') return;
        const indiceEtapas = 2;
        const maiores = registros.slice(0, 10);
        const maximo = Math.max(1, ...maiores.map(linha => Number(linha[indiceEtapas])));
        const titulo = document.createElement('h3');
        titulo.textContent = 'Etapas registradas · até 10 maiores contagens';
        const lista = document.createElement('ol');
        lista.className = 'transporte-barras';
        for (const linha of maiores) {
            const item = document.createElement('li');
            const rotulo = document.createElement('span');
            const etapas = Number(linha[indiceEtapas]);
            const nome = linha[0] + ' · ' + linha[1];
            rotulo.textContent = nome + ' · ' + numero.format(etapas);
            const barra = document.createElement('progress');
            barra.max = maximo;
            barra.value = etapas;
            barra.setAttribute('aria-hidden', 'true');
            item.append(rotulo, barra);
            lista.append(item);
        }
        area.append(titulo, lista);
    }

    function criarGraficoTimeline(registros) {
        const figura = document.createElement('figure');
        figura.className = 'transporte-timeline-grafico';
        const titulo = document.createElement('figcaption');
        titulo.textContent = 'Etapas ao longo do tempo';
        figura.append(titulo);

        const pontos = registros.flatMap(([data, observacao], indice) => {
            const partes = data?.match(/^(\d{2})\/(\d{2})\/(\d{4}) (\d{2}):(\d{2})$/);
            if (!partes) return [];
            const [, dia, mes, ano, hora, minuto] = partes;
            return [{ data, observacao, etapa: indice + 1, instante: Date.UTC(ano, mes - 1, dia, hora, minuto) }];
        });
        if (!pontos.length) {
            figura.append('Nenhuma etapa com data disponível.');
            return figura;
        }

        const namespace = 'http://www.w3.org/2000/svg';
        const svg = document.createElementNS(namespace, 'svg');
        svg.setAttribute('viewBox', '0 0 520 230');
        svg.setAttribute('role', 'img');
        svg.setAttribute('aria-label', 'Gráfico de linha com data e hora no eixo horizontal e número da etapa no eixo vertical');
        const desenho = (tipo, atributos, texto) => {
            const elemento = document.createElementNS(namespace, tipo);
            for (const [nome, valor] of Object.entries(atributos)) elemento.setAttribute(nome, valor);
            if (texto) elemento.textContent = texto;
            svg.append(elemento);
            return elemento;
        };
        const primeiro = pontos[0];
        const ultimo = pontos.at(-1);
        const duracao = ultimo.instante - primeiro.instante;
        const coordenadas = pontos.map(ponto => ({
            ...ponto,
            x: duracao ? 56 + (ponto.instante - primeiro.instante) / duracao * 430 : 271,
            y: 168 - (ponto.etapa - 1) / Math.max(1, registros.length - 1) * 135
        }));

        desenho('path', { d: 'M 48 24 V 178 H 494', class: 'timeline-eixos' });
        desenho('text', { x: 48, y: 15 }, 'Etapa');
        desenho('text', { x: 39, y: 172, 'text-anchor': 'end' }, '1');
        if (registros.length > 1) {
            desenho('text', { x: 39, y: 37, 'text-anchor': 'end' }, String(registros.length));
        }
        desenho('text', { x: 56, y: 198 }, primeiro.data);
        if (duracao) desenho('text', { x: 486, y: 198, 'text-anchor': 'end' }, ultimo.data);
        desenho('text', { x: 271, y: 223, 'text-anchor': 'middle' }, 'Data e hora');
        desenho('polyline', {
            points: coordenadas.map(({ x, y }) => x + ',' + y).join(' '),
            class: 'timeline-trajeto'
        });
        for (const ponto of coordenadas) {
            const circulo = desenho('circle', { cx: ponto.x, cy: ponto.y, r: 5, class: 'timeline-ponto' });
            const detalhe = document.createElementNS(namespace, 'title');
            detalhe.textContent = 'Etapa ' + ponto.etapa + ' · ' + ponto.data
                + (ponto.observacao ? ' · ' + ponto.observacao : '');
            circulo.append(detalhe);
        }
        figura.append(svg);
        return figura;
    }

    function renderizarProdutividade(area, registros, numero) {
        const maiores = registros.slice(0, 10);
        const escala = Math.max(1, ...maiores.flatMap(([, etapas, transportes]) =>
            [Number(etapas), Number(transportes)]));
        const grafico = document.createElement('section');
        grafico.className = 'grafico-produtividade';
        const titulo = document.createElement('h3');
        titulo.textContent = registros.length > 10
            ? 'Etapas e transportes distintos · 10 motoristas com mais etapas'
            : 'Etapas e transportes distintos';
        grafico.append(titulo);

        for (const [motorista, etapas, transportes] of maiores) {
            const grupo = document.createElement('div');
            grupo.className = 'grafico-produtividade-grupo';
            const nome = document.createElement('strong');
            nome.textContent = motorista;
            grupo.append(nome);

            for (const [rotulo, quantidade, classe] of [
                ['Etapas', etapas, 'etapas'],
                ['Transportes distintos', transportes, 'transportes']
            ]) {
                const serie = document.createElement('div');
                serie.className = 'grafico-produtividade-serie ' + classe;
                const texto = document.createElement('span');
                texto.textContent = rotulo + ' · ' + numero.format(quantidade);
                const trilho = document.createElement('span');
                trilho.className = 'grafico-produtividade-trilho';
                trilho.setAttribute('aria-hidden', 'true');
                const barra = document.createElement('span');
                barra.style.width = (Number(quantidade) / escala * 100) + '%';
                trilho.append(barra);
                serie.append(texto, trilho);
                grupo.append(serie);
            }
            grafico.append(grupo);
        }
        area.append(grafico);
    }

    for (const cartao of document.querySelectorAll('[data-transporte]')) {
        cartao.querySelector('[data-transporte-gerar]').addEventListener('click', () => abrirFiltros(cartao));
    }
    document.getElementById('transporte-imprimir').addEventListener('click', () => {
        const janela = window.open('', '_blank');
        const aviso = document.getElementById('transporte-aviso-impressao');
        aviso.textContent = '';
        if (!janela) {
            aviso.textContent = 'Permita a abertura de janelas para imprimir ou salvar em PDF.';
            return;
        }
        janela.opener = null;
        janela.document.title = previa.querySelector('h2').textContent;
        janela.document.documentElement.lang = 'pt-BR';
        const estilo = janela.document.createElement('style');
        estilo.textContent = '@page{size:A4 landscape;margin:14mm}body{font:14px Arial;color:#111}' +
            'table{width:100%;border-collapse:collapse}th,td{padding:6px;border:1px solid #aaa;text-align:left}' +
            'thead{display:table-header-group}tr{break-inside:avoid}';
        janela.document.head.append(estilo);
        janela.document.body.append(janela.document.importNode(document.getElementById('transporte-impressao'), true));
        const visualizacao = janela.document.getElementById('transporte-visualizacao');
        if (visualizacao.querySelector('.grafico-produtividade')) {
            janela.document.head.append(janela.document.importNode(
                document.getElementById('estilo-grafico-produtividade'), true));
        } else {
            visualizacao.remove();
        }
        janela.focus();
        janela.print();
    });
})();
