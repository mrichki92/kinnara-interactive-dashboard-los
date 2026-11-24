<script src="https://cdn.jsdelivr.net/npm/apexcharts"></script>

<style>
    .kinnara-wrapper {
        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
        background-color: #f1f5f9;
        padding: 20px;
        border-radius: 8px;
        color: #1e293b;
    }
    .kinnara-header h2 {
        margin: 0 0 20px 0;
        font-size: 22px;
        font-weight: 700;
        color: #0f172a;
    }
    .kpi-row {
        display: grid;
        grid-template-columns: repeat(3, 1fr);
        gap: 18px;
        margin-bottom: 20px;
    }
    .kpi-box {
        background: #ffffff;
        padding: 20px 24px;
        border-radius: 12px;
        box-shadow: 0 2px 6px rgba(15, 23, 42, 0.05);
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
    }
    .kpi-label { font-size: 13px; color: #64748b; font-weight: 500; margin-bottom: 8px; }
    .kpi-number { font-size: 24px; font-weight: 700; color: #0f172a; }
    .kpi-badge-icon {
        width: 36px; height: 36px; border-radius: 8px;
        display: flex; align-items: center; justify-content: center;
        font-weight: bold; font-size: 16px;
    }
    .chart-row {
        display: grid;
        grid-template-columns: 1.4fr 1fr;
        gap: 18px;
        margin-bottom: 20px;
    }
    .panel-card {
        background: #ffffff;
        padding: 20px 24px;
        border-radius: 12px;
        box-shadow: 0 2px 6px rgba(15, 23, 42, 0.05);
    }
    .panel-title {
        font-size: 16px; font-weight: 700; color: #0f172a; margin-bottom: 14px;
        display: flex; justify-content: space-between; align-items: center;
    }
    .tx-table { width: 100%; border-collapse: collapse; font-size: 14px; }
    .tx-table th { text-align: left; padding: 12px; border-bottom: 2px solid #e2e8f0; color: #475569; font-weight: 600; }
    .tx-table td { padding: 12px; border-bottom: 1px solid #f1f5f9; color: #1e293b; }
    .tx-table tr:hover { background-color: #f8fafc; }
    .status-pill { padding: 4px 12px; border-radius: 999px; font-size: 12px; font-weight: 600; display: inline-block; }
    .status-approved { background: #dcfce7; color: #15803d; }
    .status-pending  { background: #fef3c7; color: #b45309; }
    .status-rejected { background: #fee2e2; color: #b91c1c; }
    .btn-reset-filter {
        font-size: 12px; background: #ede9fe; color: #6d28d9;
        border: none; padding: 4px 10px; border-radius: 6px; cursor: pointer; display: none;
    }
    @media (max-width: 960px) { .kpi-row, .chart-row { grid-template-columns: 1fr; } }
</style>

<div class="kinnara-wrapper">
    <div class="kinnara-header">
        <h2>Dashboard</h2>
    </div>

    <div class="kpi-row">
        <div class="kpi-box">
            <div>
                <div class="kpi-label">Total Reimbursement</div>
                <div class="kpi-number" id="valTotalReimbursement">Rp 0</div>
            </div>
            <div class="kpi-badge-icon" style="background:#dcfce7; color:#16a34a;">&#8599;</div>
        </div>
        <div class="kpi-box">
            <div>
                <div class="kpi-label">Total Pengajuan</div>
                <div class="kpi-number" id="valTotalCount">${pendingCount!0} Transaksi</div>
            </div>
            <div class="kpi-badge-icon" style="background:#fef3c7; color:#d97706;">&#9888;</div>
        </div>
        <div class="kpi-box">
            <div>
                <div class="kpi-label">Bulan Tertinggi</div>
                <div class="kpi-number" id="valTopMonth">-</div>
            </div>
            <div class="kpi-badge-icon" style="background:#e0e7ff; color:#4f46e5;">&#128197;</div>
        </div>
    </div>

    <div class="chart-row">
        <div class="panel-card">
            <div class="panel-title">Reimbursement Chart by Month</div>
            <div id="chartByMonth"></div>
        </div>
        <div class="panel-card">
            <div class="panel-title">
                <span>Reimbursement by Person</span>
                <span style="font-size:11px; color:#64748b; font-weight:400;">(Klik slice untuk filter)</span>
            </div>
            <div id="chartByPerson"></div>
        </div>
    </div>

    <div class="panel-card">
        <div class="panel-title">
            <span>Recent Transactions <span id="filterLabel" style="color:#7c3aed; font-size:13px;"></span></span>
            <button id="btnResetFilter" class="btn-reset-filter" onclick="resetTableFilter()">Reset Filter</button>
        </div>
        <div style="overflow-x:auto;">
            <table class="tx-table">
                <thead>
                    <tr>
                        <th>Tanggal</th>
                        <th>Nama</th>
                        <th>Kategori</th>
                        <th>Jumlah</th>
                        <th>Status</th>
                    </tr>
                </thead>
                <tbody id="recentTableBody"></tbody>
            </table>
        </div>
    </div>
</div>

<script>
    var monthlyData = ${monthlyJson!'[]'};
    var personData  = ${personJson!'[]'};
    var recentData  = ${recentJson!'[]'};

    function formatRp(num) {
        return 'Rp ' + Number(num || 0).toLocaleString('id-ID');
    }

    function renderTable(filterNama) {
        var tbody = document.getElementById('recentTableBody');
        tbody.innerHTML = '';

        var filtered = filterNama
            ? recentData.filter(function(item) { return item.nama === filterNama; })
            : recentData;

        document.getElementById('filterLabel').innerText = filterNama ? '(Filter: ' + filterNama + ')' : '';
        document.getElementById('btnResetFilter').style.display = filterNama ? 'inline-block' : 'none';

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:#94a3b8;">Belum ada data transaksi</td></tr>';
            return;
        }

        var html = '';
        filtered.forEach(function(row) {
            var st = (row.status || 'Submitted').toLowerCase();
            var badgeClass = 'status-pending';
            if (st.indexOf('approv') !== -1 || st.indexOf('setuju') !== -1 || st.indexOf('selesai') !== -1) {
                badgeClass = 'status-approved';
            } else if (st.indexOf('reject') !== -1 || st.indexOf('tolak') !== -1) {
                badgeClass = 'status-rejected';
            }

            html += '<tr>'
                  + '<td>' + row.tanggal + '</td>'
                  + '<td><strong>' + row.nama + '</strong></td>'
                  + '<td>' + row.kategori + '</td>'
                  + '<td>' + formatRp(row.nominal) + '</td>'
                  + '<td><span class="status-pill ' + badgeClass + '">' + row.status + '</span></td>'
                  + '</tr>';
        });
        tbody.innerHTML = html;
    }

    function resetTableFilter() {
        renderTable(null);
    }

    document.addEventListener('DOMContentLoaded', function() {
        var totalNominal = monthlyData.reduce(function(sum, item) { return sum + item.total; }, 0);
        document.getElementById('valTotalReimbursement').innerText = formatRp(totalNominal);

        if (monthlyData.length > 0) {
            var top = monthlyData.reduce(function(a, b) { return a.total > b.total ? a : b; });
            document.getElementById('valTopMonth').innerText = top.bulan;
        }

        new ApexCharts(document.querySelector('#chartByMonth'), {
            series: [{ name: 'Total Nominal', data: monthlyData.map(function(d) { return d.total; }) }],
            chart: { type: 'bar', height: 300, toolbar: { show: false } },
            colors: ['#8b5cf6'],
            plotOptions: { bar: { borderRadius: 5, columnWidth: '48%' } },
            dataLabels: { enabled: false },
            xaxis: { categories: monthlyData.map(function(d) { return d.bulan; }) },
            yaxis: {
                labels: {
                    formatter: function(val) {
                        return (val >= 1000000) ? (val / 1000000).toFixed(1) + ' jt' : val;
                    }
                }
            },
            tooltip: { y: { formatter: function(val) { return formatRp(val); } } }
        }).render();

        new ApexCharts(document.querySelector('#chartByPerson'), {
            series: personData.map(function(d) { return d.total; }),
            labels: personData.map(function(d) { return d.nama; }),
            chart: {
                type: 'donut',
                height: 300,
                events: {
                    dataPointSelection: function(event, chartContext, config) {
                        renderTable(personData[config.dataPointIndex].nama);
                    }
                }
            },
            colors: ['#8b5cf6', '#3b82f6', '#10b981', '#06b6d4', '#f59e0b', '#ec4899'],
            legend: {
                position: 'right',
                formatter: function(seriesName, opts) {
                    return seriesName + ' — ' + formatRp(opts.w.globals.series[opts.seriesIndex]);
                }
            },
            tooltip: { y: { formatter: function(val) { return formatRp(val); } } }
        }).render();

        renderTable(null);
    });
</script>