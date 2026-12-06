(() => {
    const state = { page: 0, hasNext: true, loading: false, query: '', software: '', status: '', charts: [] };
    const $ = (id) => document.getElementById(id);
    const rows = $('activationRows');
    const loadingRow = $('loadingRow');
    const emptyState = $('emptyState');
    const formatDate = (value) => value ? new Intl.DateTimeFormat('es-MX', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value)) : '—';
    const formatDuration = (seconds) => { const days = Math.floor(seconds / 86400); const hours = Math.floor((seconds % 86400) / 3600); return days > 0 ? `${days} d ${hours} h` : `${hours} h`; };
    const showToast = (message, error = false) => { const toast = $('toast'); toast.textContent = message; toast.className = `toast visible${error ? ' error' : ''}`; window.setTimeout(() => toast.className = 'toast', 2600); };
    const api = async (url) => {
        const response = await fetch(url, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
        if (response.status === 401 || response.redirected) { window.location.assign('/login'); throw new Error('Sesión expirada'); }
        if (!response.ok) throw new Error(`Error HTTP ${response.status}`);
        return response.json();
    };

    async function loadSummary() {
        const data = await api('/api/v1/admin/summary');
        $('metricTotal').textContent = data.totalActivations.toLocaleString('es-MX');
        $('metricActive').textContent = data.activeActivations.toLocaleString('es-MX');
        $('metricExpiring').textContent = data.expiringSoon.toLocaleString('es-MX');
        $('metricMachines').textContent = data.uniqueMachines.toLocaleString('es-MX');
        $('lastActivation').textContent = `Última actividad: ${formatDate(data.lastActivationAt)}`;
        document.querySelectorAll('.skeleton-text').forEach(el => el.classList.remove('skeleton-text'));
        const softwareFilter = $('softwareFilter');
        const previous = softwareFilter.value;
        softwareFilter.replaceChildren(new Option('Todo el software', ''));
        data.softwareOptions.forEach(name => softwareFilter.add(new Option(name, name)));
        softwareFilter.value = previous;
        renderCharts(data);
    }

    async function loadSystemStatus() {
        const data = await api('/api/v1/admin/system');
        const container = $('systemHealth');
        container.classList.toggle('degraded', data.status !== 'healthy');
        container.querySelector('.health-indicator').className = `health-indicator ${data.status}`;
        container.querySelector('strong').textContent = data.status === 'healthy' ? 'Servicios operativos' : 'Atención requerida';
        $('healthDetail').textContent = `Gateway ${data.gatewayListening ? 'activo' : 'inactivo'} · KMS ${data.kmsRunning ? 'activo' : 'inactivo'} · ${formatDuration(data.uptimeSeconds)}`;
    }

    function renderCharts(data) {
        if (typeof Chart === 'undefined') return;
        state.charts.forEach(chart => chart.destroy()); state.charts = [];
        const common = { responsive: true, maintainAspectRatio: false, plugins: { legend: { labels: { color: '#aeb8cc', usePointStyle: true } } } };
        state.charts.push(new Chart($('dailyChart'), { type: 'line', data: { labels: data.daily.labels, datasets: [{ data: data.daily.values, label: 'Activaciones', borderColor: '#7c83ff', backgroundColor: 'rgba(124,131,255,.14)', fill: true, tension: .35, pointRadius: 3, pointBackgroundColor: '#b777ff' }] }, options: { ...common, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { color: '#7f8ba3' } }, y: { beginAtZero: true, grid: { color: 'rgba(255,255,255,.05)' }, ticks: { color: '#7f8ba3', precision: 0 } } } } }));
        state.charts.push(new Chart($('softwareChart'), { type: 'doughnut', data: { labels: data.software.labels, datasets: [{ data: data.software.values, backgroundColor: ['#7c83ff', '#b777ff', '#42d3a5', '#f5b94c', '#ff6b8b'], borderWidth: 0, hoverOffset: 8 }] }, options: { ...common, cutout: '70%', plugins: { legend: { position: 'bottom', labels: { color: '#aeb8cc', usePointStyle: true, padding: 16 } } } } }));
    }

    function rowFor(item) {
        const tr = document.createElement('tr');
        [item.machineName || 'Sin nombre', item.ipAddress, item.softwareName, formatDate(item.activationDate), formatDate(item.expiryDate)].forEach((value, index) => { const td = document.createElement('td'); td.textContent = value; if (index === 0) td.className = 'machine-cell'; tr.appendChild(td); });
        const status = document.createElement('td'); const badge = document.createElement('span'); badge.className = `status-badge status-${item.status}`; badge.textContent = { active: 'Vigente', expiring: 'Por vencer', expired: 'Vencida' }[item.status] || item.status; status.appendChild(badge); tr.appendChild(status); return tr;
    }

    async function loadActivations(reset = false) {
        if (state.loading || (!state.hasNext && !reset)) return;
        if (reset) { state.page = 0; state.hasNext = true; rows.replaceChildren(); loadingRow.textContent = 'Cargando registros…'; }
        state.loading = true; loadingRow.hidden = false; emptyState.hidden = true;
        const params = new URLSearchParams({ page: state.page, size: 25 });
        if (state.query) params.set('query', state.query); if (state.software) params.set('software', state.software); if (state.status) params.set('status', state.status);
        try {
            const data = await api(`/api/v1/admin/activations?${params}`); const fragment = document.createDocumentFragment(); data.items.forEach(item => fragment.appendChild(rowFor(item))); rows.appendChild(fragment);
            $('resultCount').textContent = data.totalElements.toLocaleString('es-MX'); state.hasNext = data.hasNext; state.page += 1; loadingRow.hidden = true; emptyState.hidden = data.totalElements !== 0;
            if (!state.hasNext && data.totalElements > 0) { loadingRow.textContent = 'Fin del historial'; loadingRow.hidden = false; }
        } catch (error) { loadingRow.hidden = true; showToast('No fue posible cargar las activaciones', true); console.error(error); } finally { state.loading = false; }
    }

    function updateExportLink() { const params = new URLSearchParams(); if (state.query) params.set('query', state.query); if (state.software) params.set('software', state.software); if (state.status) params.set('status', state.status); $('exportBtn').href = `/api/v1/admin/activations.csv${params.size ? `?${params}` : ''}`; }
    function resetFromFilters() { state.query = $('searchInput').value.trim(); state.software = $('softwareFilter').value; state.status = $('statusFilter').value; updateExportLink(); loadActivations(true); }

    let debounce;
    $('searchInput').addEventListener('input', () => { clearTimeout(debounce); debounce = setTimeout(resetFromFilters, 300); });
    $('softwareFilter').addEventListener('change', resetFromFilters); $('statusFilter').addEventListener('change', resetFromFilters);
    $('refreshBtn').addEventListener('click', async () => { try { await Promise.all([loadSummary(), loadSystemStatus()]); await loadActivations(true); showToast('Panel actualizado'); } catch (error) { showToast('No se pudo actualizar el panel', true); } });
    $('copyEndpointBtn').addEventListener('click', async (event) => { await navigator.clipboard.writeText(event.currentTarget.dataset.endpoint); showToast('Endpoint copiado'); });
    new IntersectionObserver(entries => { if (entries[0].isIntersecting) loadActivations(); }, { rootMargin: '300px' }).observe($('loadSentinel'));
    Promise.all([loadSummary(), loadSystemStatus(), loadActivations()]).catch(error => { console.error(error); showToast('No se pudo iniciar el panel', true); });
})();
