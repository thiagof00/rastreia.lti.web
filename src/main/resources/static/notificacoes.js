const contadorNotificacoes = document.getElementById('notificacoes-contagem');

if (contadorNotificacoes) {
    let consultando = false;

    async function atualizarNotificacoes() {
        if (document.hidden || consultando) return;
        consultando = true;

        try {
            const resposta = await fetch(contadorNotificacoes.dataset.url, { cache: 'no-store' });
            if (!resposta.ok || resposta.redirected) return;
            const total = await resposta.json();
            if (contadorNotificacoes.textContent === String(total)) return;

            contadorNotificacoes.textContent = total;
            contadorNotificacoes.hidden = total === 0;
            contadorNotificacoes.setAttribute('aria-label',
                total === 1 ? '1 solicitação pendente' : total + ' solicitações pendentes');
        } catch {
            // A próxima consulta atualiza o contador quando a conexão voltar.
        } finally {
            consultando = false;
        }
    }

    atualizarNotificacoes();
    window.setInterval(atualizarNotificacoes, 15000);
    document.addEventListener('visibilitychange', atualizarNotificacoes);
}
