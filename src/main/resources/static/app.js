const state = {
  page: 0,
  size: 25,
  sort: 'updatedAt,desc',
  totalPages: 0,
  latencySeries: [],
  throughputSeries: [],
};

const elements = {
  envPill: document.getElementById('envPill'),
  healthDot: document.getElementById('healthDot'),
  healthLabel: document.getElementById('healthLabel'),
  healthMeta: document.getElementById('healthMeta'),
  totalInventory: document.getElementById('totalInventory'),
  ingestThroughput: document.getElementById('ingestThroughput'),
  batchSize: document.getElementById('batchSize'),
  queryLatency: document.getElementById('queryLatency'),
  lastQueryLatency: document.getElementById('lastQueryLatency'),
  lastIngestDuration: document.getElementById('lastIngestDuration'),
  latencyChart: document.getElementById('latencyChart'),
  ingestTableBody: document.getElementById('ingestTableBody'),
  csvInput: document.getElementById('csvInput'),
  uploadZone: document.getElementById('uploadZone'),
  uploadMeta: document.getElementById('uploadMeta'),
  resultsBody: document.getElementById('resultsBody'),
  emptyState: document.getElementById('emptyState'),
  statusDistribution: document.getElementById('statusDistribution'),
  pageLabel: document.getElementById('pageLabel'),
  activityLog: document.getElementById('activityLog'),
  miniLog: document.getElementById('miniLog'),
  toast: document.getElementById('toast'),
};

const buttons = {
  addRow: document.getElementById('addRow'),
  submitIngest: document.getElementById('submitIngest'),
  uploadCsv: document.getElementById('uploadCsv'),
  resetFilters: document.getElementById('resetFilters'),
  runQuery: document.getElementById('runQuery'),
  prevPage: document.getElementById('prevPage'),
  nextPage: document.getElementById('nextPage'),
  runSampleIngest: document.getElementById('runSampleIngest'),
  refreshOverview: document.getElementById('refreshOverview'),
};

const queryForm = document.getElementById('queryForm');
const quickStatusChips = document.getElementById('quickStatusChips');

function setEnv() {
  const host = window.location.hostname || 'localhost';
  const label = host.includes('localhost') || host.includes('127.0.0.1') ? 'Local' : host;
  elements.envPill.textContent = `Env: ${label}`;
}

function formatNumber(value) {
  if (value === null || value === undefined) {
    return '--';
  }
  return Number(value).toLocaleString('en-US');
}

function formatMs(value) {
  if (value === null || value === undefined) {
    return '-- ms';
  }
  return `${Math.round(value)} ms`;
}

function logActivity(message, tone = 'info') {
  const time = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
  const item = document.createElement('li');
  item.innerHTML = `<span>${message}</span><span class="time">${time}</span>`;
  elements.activityLog.prepend(item);

  const miniItem = document.createElement('li');
  miniItem.textContent = `${time} ${message}`;
  elements.miniLog.prepend(miniItem);

  while (elements.miniLog.children.length > 5) {
    elements.miniLog.removeChild(elements.miniLog.lastChild);
  }

  showToast(message, tone);
}

function showToast(message, tone) {
  elements.toast.textContent = message;
  elements.toast.style.background = tone === 'error' ? '#1f0f0f' : '#1b242b';
  elements.toast.classList.add('show');
  clearTimeout(elements.toastTimer);
  elements.toastTimer = setTimeout(() => elements.toast.classList.remove('show'), 2200);
}

async function checkHealth() {
  try {
    const start = performance.now();
    const response = await fetch('/actuator/health');
    const elapsed = performance.now() - start;
    if (!response.ok) {
      throw new Error('Health check failed');
    }
    const payload = await response.json();
    elements.healthDot.className = 'status-dot ok';
    elements.healthLabel.textContent = payload.status || 'UP';
    elements.healthMeta.textContent = `Checked ${Math.round(elapsed)} ms ago`;
  } catch (error) {
    elements.healthDot.className = 'status-dot bad';
    elements.healthLabel.textContent = 'Down';
    elements.healthMeta.textContent = 'Unable to reach /actuator/health';
  }
}

function addIngestRow(data = {}) {
  const row = document.createElement('tr');
  row.className = 'ingest-row';
  row.innerHTML = `
    <td><input type="text" value="${data.sku || ''}" placeholder="SKU-100" required></td>
    <td><input type="text" value="${data.location || ''}" placeholder="WH-1" required></td>
    <td><input type="number" min="0" value="${data.quantity ?? ''}" placeholder="0" required></td>
    <td>
      <select required>
        <option value="AVAILABLE" ${data.status === 'AVAILABLE' ? 'selected' : ''}>AVAILABLE</option>
        <option value="RESERVED" ${data.status === 'RESERVED' ? 'selected' : ''}>RESERVED</option>
        <option value="IN_TRANSIT" ${data.status === 'IN_TRANSIT' ? 'selected' : ''}>IN_TRANSIT</option>
        <option value="DAMAGED" ${data.status === 'DAMAGED' ? 'selected' : ''}>DAMAGED</option>
        <option value="OUT_OF_STOCK" ${data.status === 'OUT_OF_STOCK' ? 'selected' : ''}>OUT_OF_STOCK</option>
      </select>
    </td>
    <td><input type="text" value="${data.source || ''}" placeholder="erp"></td>
    <td><button type="button" class="icon-button" aria-label="Remove row">Remove</button></td>
  `;

  row.querySelector('.icon-button').addEventListener('click', () => row.remove());
  elements.ingestTableBody.appendChild(row);
}

function gatherIngestRows() {
  const rows = Array.from(elements.ingestTableBody.querySelectorAll('tr'));
  return rows.map((row) => {
    const inputs = row.querySelectorAll('input, select');
    const quantityValue = inputs[2].value.trim();
    if (!quantityValue) {
      return null;
    }
    const quantity = Number(quantityValue);
    return {
      sku: inputs[0].value.trim(),
      location: inputs[1].value.trim(),
      quantity,
      status: inputs[3].value,
      source: inputs[4].value.trim() || null,
      attributes: { channel: 'ui' },
    };
  }).filter(item => item && item.sku && item.location && !Number.isNaN(item.quantity));
}

async function ingestBatch(items) {
  if (!items.length) {
    showToast('Add at least one valid row.', 'error');
    return;
  }
  buttons.submitIngest.disabled = true;
  try {
    const start = performance.now();
    const response = await fetch('/api/v1/inventory/batch', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ items }),
    });
    const elapsed = performance.now() - start;
    const payload = await response.json();

    if (!response.ok || payload.status === 'error') {
      throw new Error(payload.error?.message || 'Ingest failed');
    }

    const result = payload.data;
    const throughput = result.durationMs ? (result.processed / (result.durationMs / 1000)) : 0;
    elements.ingestThroughput.textContent = `${formatNumber(throughput)} / sec`;
    elements.lastIngestDuration.textContent = formatMs(result.durationMs);

    state.throughputSeries.push(throughput);
    logActivity(`Ingested ${result.processed} items in ${result.durationMs} ms`);
    await refreshOverview();
  } catch (error) {
    showToast(error.message, 'error');
  } finally {
    buttons.submitIngest.disabled = false;
  }
}

async function uploadCsv(file) {
  if (!file) {
    showToast('Choose a CSV file to upload.', 'error');
    return;
  }
  buttons.uploadCsv.disabled = true;
  try {
    const formData = new FormData();
    formData.append('file', file);
    const start = performance.now();
    const response = await fetch('/api/v1/inventory/upload', {
      method: 'POST',
      body: formData,
    });
    const elapsed = performance.now() - start;
    const payload = await response.json();

    if (!response.ok || payload.status === 'error') {
      throw new Error(payload.error?.message || 'Upload failed');
    }

    elements.lastIngestDuration.textContent = formatMs(payload.data.durationMs || elapsed);
    logActivity(`CSV upload processed ${payload.data.processed} rows`);
    await refreshOverview();
  } catch (error) {
    showToast(error.message, 'error');
  } finally {
    buttons.uploadCsv.disabled = false;
  }
}

function buildQueryParams(pageOverride) {
  const formData = new FormData(queryForm);
  const params = new URLSearchParams();
  const statusSelect = queryForm.querySelector('select[name="status"]');
  const statuses = Array.from(statusSelect.selectedOptions).map((option) => option.value);

  for (const [key, value] of formData.entries()) {
    if (!value) {
      continue;
    }
    if (key === 'status') {
      continue;
    }
    params.set(key, value);
  }

  if (statuses.length) {
    params.set('status', statuses.join(','));
  }

  const size = Number(params.get('size') || state.size);
  state.size = size;
  params.set('size', size);
  params.set('page', pageOverride ?? state.page);
  return params;
}

async function queryInventory(pageOverride) {
  buttons.runQuery.disabled = true;
  try {
    const params = buildQueryParams(pageOverride);
    const start = performance.now();
    const response = await fetch(`/api/v1/inventory?${params.toString()}`);
    const elapsed = performance.now() - start;
    const payload = await response.json();

    if (!response.ok || payload.status === 'error') {
      throw new Error(payload.error?.message || 'Query failed');
    }

    const meta = payload.meta?.page;
    const items = payload.data || [];
    state.page = meta?.page ?? 0;
    state.totalPages = meta?.totalPages ?? 0;

    elements.pageLabel.textContent = `Page ${state.page + 1} of ${state.totalPages || 1}`;
    buttons.prevPage.disabled = state.page <= 0;
    buttons.nextPage.disabled = state.page + 1 >= state.totalPages;

    elements.queryLatency.textContent = formatMs(elapsed);
    elements.lastQueryLatency.textContent = formatMs(elapsed);
    state.latencySeries.push(elapsed);
    renderSparkline(elements.latencyChart, state.latencySeries, '#2b8ea5');

    renderResults(items);
    renderStatusDistribution(items);
    elements.totalInventory.textContent = formatNumber(meta?.totalElements || 0);
    logActivity(`Query returned ${items.length} records`);
  } catch (error) {
    showToast(error.message, 'error');
  } finally {
    buttons.runQuery.disabled = false;
  }
}

function renderResults(items) {
  elements.resultsBody.innerHTML = '';
  if (!items.length) {
    elements.emptyState.style.display = 'block';
    return;
  }
  elements.emptyState.style.display = 'none';

  items.forEach((item) => {
    const row = document.createElement('tr');
    const statusClass = `status-pill status-${item.status}`;
    row.innerHTML = `
      <td>${item.sku}</td>
      <td>${item.location}</td>
      <td><span class="${statusClass}">${item.status}</span></td>
      <td>${formatNumber(item.quantity)}</td>
      <td>${item.source || '-'}</td>
      <td>${item.updatedAt ? new Date(item.updatedAt).toLocaleString() : '-'}</td>
    `;
    elements.resultsBody.appendChild(row);
  });
}

function renderStatusDistribution(items) {
  const counts = items.reduce((acc, item) => {
    acc[item.status] = (acc[item.status] || 0) + 1;
    return acc;
  }, {});

  elements.statusDistribution.innerHTML = '';
  Object.entries(counts).forEach(([status, count]) => {
    const pill = document.createElement('div');
    pill.className = `status-bar status-${status}`;
    pill.textContent = `${status}: ${count}`;
    elements.statusDistribution.appendChild(pill);
  });
}

function renderSparkline(canvas, data, color) {
  if (!canvas) {
    return;
  }
  const ctx = canvas.getContext('2d');
  const width = canvas.width;
  const height = canvas.height;
  ctx.clearRect(0, 0, width, height);

  const max = Math.max(...data, 1);
  const min = Math.min(...data, 0);
  const points = data.slice(-20).map((value, index, arr) => {
    const x = (index / (arr.length - 1 || 1)) * (width - 20) + 10;
    const y = height - 10 - ((value - min) / (max - min || 1)) * (height - 20);
    return { x, y };
  });

  ctx.strokeStyle = color;
  ctx.lineWidth = 2;
  ctx.beginPath();
  points.forEach((point, index) => {
    if (index === 0) {
      ctx.moveTo(point.x, point.y);
    } else {
      ctx.lineTo(point.x, point.y);
    }
  });
  ctx.stroke();

  ctx.fillStyle = 'rgba(43, 142, 165, 0.15)';
  ctx.lineTo(width - 10, height - 10);
  ctx.lineTo(10, height - 10);
  ctx.closePath();
  ctx.fill();
}

async function refreshOverview() {
  try {
    const response = await fetch('/api/v1/inventory?size=1&page=0&sort=updatedAt,desc');
    const payload = await response.json();
    if (response.ok && payload.meta?.page) {
      elements.totalInventory.textContent = formatNumber(payload.meta.page.totalElements || 0);
    }
  } catch (error) {
    showToast('Failed to refresh overview', 'error');
  }
}

function initQuickFilters() {
  quickStatusChips.querySelectorAll('.chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      chip.classList.toggle('active');
      const statusSelect = queryForm.querySelector('select[name="status"]');
      const selected = new Set(Array.from(statusSelect.selectedOptions).map((option) => option.value));
      const status = chip.dataset.status;
      if (selected.has(status)) {
        selected.delete(status);
      } else {
        selected.add(status);
      }
      Array.from(statusSelect.options).forEach((option) => {
        option.selected = selected.has(option.value);
      });
    });
  });
}

function bindEvents() {
  buttons.addRow.addEventListener('click', () => addIngestRow());
  buttons.submitIngest.addEventListener('click', () => ingestBatch(gatherIngestRows()));
  buttons.uploadCsv.addEventListener('click', () => uploadCsv(elements.csvInput.files[0]));
  buttons.resetFilters.addEventListener('click', () => {
    queryForm.reset();
    state.page = 0;
    queryInventory(0);
  });
  buttons.runQuery.addEventListener('click', () => queryInventory(0));
  buttons.prevPage.addEventListener('click', () => queryInventory(state.page - 1));
  buttons.nextPage.addEventListener('click', () => queryInventory(state.page + 1));
  buttons.runSampleIngest.addEventListener('click', () => {
    const sample = Array.from({ length: 5 }, (_, idx) => ({
      sku: `SKU-${Math.floor(Math.random() * 1000)}`,
      location: `WH-${(idx % 3) + 1}`,
      quantity: Math.floor(Math.random() * 200),
      status: 'AVAILABLE',
      source: 'sample',
      attributes: { channel: 'sample' },
    }));
    ingestBatch(sample);
  });
  buttons.refreshOverview.addEventListener('click', refreshOverview);

  elements.csvInput.addEventListener('change', () => {
    const file = elements.csvInput.files[0];
    elements.uploadMeta.textContent = file ? file.name : 'No file selected.';
  });

  elements.uploadZone.addEventListener('dragover', (event) => {
    event.preventDefault();
    elements.uploadZone.classList.add('dragover');
  });

  elements.uploadZone.addEventListener('dragleave', () => {
    elements.uploadZone.classList.remove('dragover');
  });

  elements.uploadZone.addEventListener('drop', (event) => {
    event.preventDefault();
    elements.uploadZone.classList.remove('dragover');
    const file = event.dataTransfer.files[0];
    if (file) {
      elements.csvInput.files = event.dataTransfer.files;
      elements.uploadMeta.textContent = file.name;
    }
  });
}

function seedRows() {
  addIngestRow({ sku: 'SKU-100', location: 'WH-1', quantity: 120, status: 'AVAILABLE', source: 'erp' });
  addIngestRow({ sku: 'SKU-200', location: 'WH-2', quantity: 40, status: 'RESERVED', source: 'wms' });
  addIngestRow({ sku: 'SKU-300', location: 'WH-3', quantity: 0, status: 'OUT_OF_STOCK', source: 'audit' });
}

async function init() {
  setEnv();
  seedRows();
  bindEvents();
  initQuickFilters();
  await checkHealth();
  await refreshOverview();
  renderSparkline(elements.latencyChart, [0], '#2b8ea5');
}

init();
