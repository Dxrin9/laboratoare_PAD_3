// ============================================================
// CONFIG
// ============================================================
// Trimitem totul prin Nginx (care face proxy către smart-proxy)
const PROXY_URL = window.location.origin; 

const REFRESH_INTERVAL_MS = 3000;

// ============================================================
// STATE
// ============================================================
let latencyChart = null;
let chartData = {
    labels: [],
    p50: [],
    p95: [],
    p99: []
};

// ============================================================
// INIT
// ============================================================
document.addEventListener('DOMContentLoaded', () => {
    initChart();
    refreshAll();
    setInterval(refreshAll, REFRESH_INTERVAL_MS);
});

// ============================================================
// REFRESH ALL
// ============================================================
async function refreshAll() {
    // Acum salvăm scroll-ul din <main>, nu din window
    const mainEl = document.querySelector('main');
    const scrollTop = mainEl.scrollTop;

    try {
        await Promise.all([
            refreshMetrics(),
            refreshCircuits(),
            refreshDiscovery()
        ]);
        setStatus(true);
        document.getElementById('last-update').textContent =
            new Date().toLocaleTimeString('ro-RO');
    } catch (e) {
        console.error('Refresh failed:', e);
        setStatus(false);
    }

    // Restaurăm scroll-ul pe <main>
    mainEl.scrollTop = scrollTop;
}

function setStatus(online) {
    const dot = document.getElementById('status-dot');
    dot.classList.toggle('online', online);
    dot.classList.toggle('offline', !online);
}

// ============================================================
// METRICS (p50/p95/p99, cache, queue)
// ============================================================
async function refreshMetrics() {
    const res = await fetch(`${PROXY_URL}/metrics`);
    const data = await res.json();

    // Global latency
    const g = data.requests.global;
    document.getElementById('p50').textContent = g.p50 || 0;
    document.getElementById('p95').textContent = g.p95 || 0;
    document.getElementById('p99').textContent = g.p99 || 0;
    document.getElementById('total-requests').textContent = data.requests.totalRequests || 0;
    document.getElementById('error-rate').textContent = (data.requests.errorRate || 0).toFixed(2);

    // Color p99 based on threshold
    const p99El = document.getElementById('p99');
    p99El.classList.remove('success', 'warning', 'danger');
    if (g.p99 < 100) p99El.classList.add('success');
    else if (g.p99 < 1000) p99El.classList.add('warning');
    else p99El.classList.add('danger');

    // Cache
    document.getElementById('cache-hit-ratio').textContent = (data.cache.hitRatio || 0).toFixed(1);
    document.getElementById('cache-hits').textContent = data.cache.hits || 0;
    document.getElementById('cache-misses').textContent = data.cache.misses || 0;

    // Priority Queue
    const q = data.priorityQueue || {};
    document.getElementById('queue-high').textContent = q.high || 0;
    document.getElementById('queue-normal').textContent = q.normal || 0;
    document.getElementById('queue-low').textContent = q.low || 0;
    document.getElementById('queue-enqueued').textContent = q.enqueued || 0;
    document.getElementById('queue-processed').textContent = q.processed || 0;

    // Endpoints table
    renderEndpoints(data.requests.endpoints || {});

    // Update chart
    updateChart(g.p50 || 0, g.p95 || 0, g.p99 || 0);
}

let lastEndpointsHash = '';

function renderEndpoints(endpoints) {
    const hash = JSON.stringify(endpoints);
    if (hash === lastEndpointsHash) return;
    lastEndpointsHash = hash;

    const tbody = document.getElementById('endpoints-body');
    const entries = Object.entries(endpoints);

    if (entries.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="loading">Nicio metrică încă</td></tr>';
        return;
    }

    tbody.innerHTML = entries.map(([path, m]) => {
        const statusCounts = Object.entries(m.statusCounts || {})
            .map(([code, count]) => `${code}:${count}`).join(' ');
        const backendCounts = Object.entries(m.backendCounts || {})
            .map(([b, count]) => `${b}:${count}`).join(' ');
        return `
            <tr>
                <td><code>${path}</code></td>
                <td>${m.count || 0}</td>
                <td>${m.p50 || 0}ms</td>
                <td>${m.p95 || 0}ms</td>
                <td>${m.p99 || 0}ms</td>
                <td>${m.errors || 0}</td>
                <td>${statusCounts || '—'}</td>
                <td>${backendCounts || '—'}</td>
            </tr>
        `;
    }).join('');
}

// ============================================================
// CIRCUITS (state per backend)
// ============================================================
async function refreshCircuits() {
    try {
        const res = await fetch(`${PROXY_URL}/circuit/status`);
        const data = await res.json();
        window.circuitData = data;  // cache pentru renderBackends
    } catch (e) {
        window.circuitData = [];
    }
}

// ============================================================
// DISCOVERY (backends healthy)
// ============================================================
async function refreshDiscovery() {
    try {
        const res = await fetch(`${PROXY_URL}/admin/backends`);
        const backends = await res.json();
        window.backendData = backends || [];
        renderBackends(window.backendData);
    } catch (e) {
        console.error('Discovery failed:', e);
        window.backendData = [];
        renderBackends([]);
    }
}

let lastBackendsHash = '';

function renderBackends(backends) {
    const tbody = document.getElementById('backends-body');
    if (!backends || backends.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" class="loading">Niciun backend înregistrat</td></tr>';
        return;
    }

    tbody.innerHTML = backends.map(b => {
        const isOpen = b.circuit === 'OPEN';
        const isHalf = b.circuit === 'HALF_OPEN';
        const circuitClass = isOpen ? 'badge-open' : (isHalf ? 'badge-half-open' : 'badge-closed');
        return `
            <tr>
                <td><strong>${b.id}</strong></td>
                <td><span class="badge badge-up">${b.status}</span></td>
                <td><span class="badge ${circuitClass}">${b.circuit}</span></td>
                <td>${b.failures || 0}</td>
                <td>
                    <button onclick="killBackend('${b.id}')" class="btn-danger btn-sm">💀 Kill</button>
                    <button onclick="restartBackend('${b.id}')" class="btn-success btn-sm">♻️ Restart</button>
                </td>
            </tr>
        `;
    }).join('');
}

// ============================================================
// CHART
// ============================================================
function initChart() {
    const ctx = document.getElementById('latency-chart').getContext('2d');
    latencyChart = new Chart(ctx, {
        type: 'line',
        data: {
            labels: chartData.labels,
            datasets: [
                { label: 'p50', data: chartData.p50, borderColor: '#22c55e', backgroundColor: 'rgba(34,197,94,0.1)', tension: 0.3, fill: true },
                { label: 'p95', data: chartData.p95, borderColor: '#f59e0b', backgroundColor: 'rgba(245,158,11,0.1)', tension: 0.3, fill: true },
                { label: 'p99', data: chartData.p99, borderColor: '#ef4444', backgroundColor: 'rgba(239,68,68,0.1)', tension: 0.3, fill: true }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            animation: { duration: 300 },
            scales: {
                y: { beginAtZero: true, title: { display: true, text: 'Latență (ms)', color: '#94a3b8' }, ticks: { color: '#94a3b8' } },
                x: { ticks: { color: '#94a3b8', maxTicksLimit: 10 } }
            },
            plugins: {
                legend: { labels: { color: '#e2e8f0' } }
            }
        }
    });
}

function updateChart(p50, p95, p99) {
    const now = new Date().toLocaleTimeString('ro-RO');
    chartData.labels.push(now);
    chartData.p50.push(p50);
    chartData.p95.push(p95);
    chartData.p99.push(p99);

    // Păstrează ultimele 30 puncte
    if (chartData.labels.length > 30) {
        chartData.labels.shift();
        chartData.p50.shift();
        chartData.p95.shift();
        chartData.p99.shift();
    }

    latencyChart.update('none');
}

// ============================================================
// DEMO ACTIONS
// ============================================================
async function flushCache() {
    log('Flush cache...');
    try {
        await fetch(`${PROXY_URL}/cache/flush`, { method: 'DELETE' });
        log('✅ Cache flushed', 'ok');
        refreshAll();
    } catch (e) {
        log('❌ Flush failed: ' + e.message, 'error');
    }
}

async function generateTraffic(count) {
    log(`Generating ${count} requests...`);
    
    let postId = null;
    try {
        const createRes = await fetch(`${PROXY_URL}/api/posts`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ userId: 'user1', text: 'Traffic test ' + Date.now() })
        });
        if (!createRes.ok) throw new Error(`POST failed: HTTP ${createRes.status}`);
        const post = await createRes.json();
        postId = post.id;
        log(`✅ Post creat: ${postId}`, 'ok');
    } catch (e) {
        log(`❌ Eroare: ${e.message}`, 'error');
        return;
    }

    const start = Date.now();
    const promises = [];
    for (let i = 0; i < count; i++) {
        const priority = i % 10 === 0 ? 'high' : (i % 3 === 0 ? 'low' : 'normal');
        await new Promise(r => setTimeout(r, 20)); // ← 20ms delay
        promises.push(
            fetch(`${PROXY_URL}/api/posts/${postId}`, {
                headers: { 'X-Priority': priority }
            }).then(r => r.status).catch(() => 0)
        );
    }
    
    const results = await Promise.all(promises);
    const ok = results.filter(s => s === 200).length;
    const total = Date.now() - start;
    log(`✅ ${ok}/${count} OK în ${total}ms`, 'ok');
    refreshAll();
}

async function testXml() {
    log('Test XML (GET with Accept: application/xml)...');
    try {
        const createRes = await fetch(`${PROXY_URL}/api/posts`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ userId: 'xml-test', text: 'XML test' })
        });
        if (!createRes.ok) {
            throw new Error(`Create failed: ${createRes.status}`);
        }
        const post = await createRes.json();
        const res = await fetch(`${PROXY_URL}/api/posts/${post.id}`, {
            headers: { 'Accept': 'application/xml' }
        });
        const xml = await res.text();
        log(`✅ XML response (${xml.length} bytes): ${xml.substring(0, 80)}...`, 'ok');
    } catch (e) {
        log('❌ XML test failed: ' + e.message, 'error');
    }
}

async function resetMetrics() {
    log('🔄 Resetting metrics...');
    try {
        await fetch(`${PROXY_URL}/metrics/reset`, { method: 'POST' });
        log('✅ Metrics reset', 'ok');
        refreshAll();
    } catch (e) {
        log('❌ Reset failed: ' + e.message, 'error');
    }
}

async function slowBackend() {
    const backendId = prompt("Ce backend vrei să încetinești? (dw-1, dw-2, dw-3):");
    if (!backendId) return;
    
    const delay = prompt("Câte milisecunde să adaug? (ex: 3000 pentru 3 secunde):", "3000");
    if (!delay) return;

    log(`🐢 Making ${backendId} slow (${delay}ms)...`);
    try {
        const res = await fetch(`${PROXY_URL}/admin/slow/${backendId}?delayMs=${delay}`, {
            method: 'POST'
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        log(`✅ ${backendId} is now slow (+${delay}ms)`, 'ok');
        refreshAll();
    } catch (e) {
        log(`❌ Slow failed: ${e.message}`, 'error');
    }
}

// Adaugă și funcția de reset (pentru butonul Restart)
async function restartBackend(backendId) {
    if (!backendId) {
        backendId = prompt("Backend ID (dw-1, dw-2, dw-3):");
        if (!backendId) return;
    }
    log(`♻️ Restarting ${backendId}...`);
    try {
        // Reset circuit breaker
        await fetch(`${PROXY_URL}/admin/circuit/${backendId}/close`, { method: 'POST' });
        // Reset chaos (dacă era slow)
        await fetch(`${PROXY_URL}/admin/reset/${backendId}`, { method: 'POST' });
        log(`✅ ${backendId} circuit CLOSED & chaos reset`, 'ok');
        refreshAll();
    } catch (e) {
        log(`❌ Restart failed: ${e.message}`, 'error');
    }
}

async function killBackend(backendId) {
    if (!backendId) {
        backendId = prompt("Backend ID (dw-1, dw-2, dw-3):");
        if (!backendId) return;
    }
    log(`💀 Killing ${backendId} (circuit OPEN)...`);
    try {
        await fetch(`${PROXY_URL}/admin/circuit/${backendId}/open`, { method: 'POST' });
        log(`✅ ${backendId} circuit OPEN`, 'ok');
        refreshAll();
    } catch (e) {
        log(`❌ Kill failed: ${e.message}`, 'error');
    }
}

function log(message, type = '') {
    const logEl = document.getElementById('demo-log');
    const entry = document.createElement('div');
    entry.className = 'log-entry ' + type;
    entry.textContent = `[${new Date().toLocaleTimeString('ro-RO')}] ${message}`;
    logEl.insertBefore(entry, logEl.firstChild);
    
    // Păstrează ultimele 20 log-uri
    while (logEl.children.length > 20) {
        logEl.removeChild(logEl.lastChild);
    }
}