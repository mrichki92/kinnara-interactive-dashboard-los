<script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
<script src="https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2"></script>

<style>
    .kinnara-dash { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; padding: 15px; background: #f8fafc; }
    .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 16px; margin-bottom: 24px; }
    .kpi-card { background: #fff; padding: 20px; border-radius: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.06); border-left: 4px solid #2563eb; }
    .kpi-card.green { border-left-color: #10b981; }
    .kpi-card.orange { border-left-color: #f59e0b; }
    .kpi-title { font-size: 13px; color: #64748b; text-transform: uppercase; font-weight: 600; margin-bottom: 6px; }
    .kpi-val { font-size: 22px; font-weight: 700; color: #1e293b; }
    /* [DIKEMBALIKAN] Style sub-teks perbandingan total aplikasi */
    .kpi-sub { font-size: 12px; color: #64748b; margin-top: 6px; font-weight: 500; }
    .dash-box { background: #fff; padding: 20px; border-radius: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.06); margin-bottom: 20px; }
    .pie-wrapper { height: 340px; max-width: 520px; margin: 0 auto; position: relative; }
    .dash-table { width: 100%; border-collapse: collapse; margin-top: 12px; font-size: 14px; }
    .dash-table th, .dash-table td { padding: 12px; text-align: left; border-bottom: 1px solid #e2e8f0; }
    .dash-table th { background: #f1f5f9; color: #334155; font-weight: 600; }
    .text-right { text-align: right !important; }
</style>

<div class="kinnara-dash">
    <!-- KPI CARDS -->
    <div class="kpi-grid">
        <div class="kpi-card">
            <div class="kpi-title">Total Pinjaman (Approved)</div>
            <div class="kpi-val" id="kpiTotal">Rp 0</div>
        </div>

        <#if mode == "USER">
            <div class="kpi-card orange">
                <div class="kpi-title">Sisa Pinjaman Berjalan</div>
                <div class="kpi-val" id="kpiSisa">Rp 0</div>
            </div>
            <div class="kpi-card green">
                <div class="kpi-title">Total Tenor (Bulan)</div>
                <div class="kpi-val">${kpiTotalTenor} Bulan (${kpiJumlahAplikasi} Pinjaman)</div>
            </div>
        <#else>
            <div class="kpi-card green">
                <div class="kpi-title">Total Kontrak Disetujui</div>
                <div class="kpi-val">${kpiJumlahAplikasi} Aplikasi</div>
                <!-- [DIKEMBALIKAN] Teks perbandingan dari total keseluruhan aplikasi -->
                <div class="kpi-sub">Dari total <strong>${kpiTotalSemuaAplikasi}</strong> aplikasi</div>
            </div>
        </#if>
    </div>

    <!-- PIE CHART SECTION -->
    <div class="dash-box">
        <h3 style="margin-top:0; color:#1e293b; text-align:center;">
            <#if mode == "USER">Proporsi Pinjaman Terbayar vs Sisa Pinjaman (%)
            <#elseif mode == "BRANCH_MANAGER">Proporsi Pencairan Pinjaman Cabang per Bulan (%)
            <#else>Proporsi Pencairan Pinjaman per Cabang (%)</#if>
        </h3>
        <div class="pie-wrapper">
            <canvas id="losChart"></canvas>
        </div>
    </div>

    <!-- DETAIL TABLE -->
    <div class="dash-box">
        <h3 style="margin-top:0; color:#1e293b;">Rincian Data (Approved)</h3>
        <table class="dash-table" id="losTable">
            <thead>
                <#if mode == "USER">
                    <tr>
                        <th>No. Aplikasi</th>
                        <th>Tanggal Approve</th>
                        <th class="text-right">Total Pinjaman</th>
                        <th>Tenor / Berjalan</th>
                        <th class="text-right">Sisa Pinjaman</th>
                    </tr>
                <#else>
                    <tr>
                        <th>No. Aplikasi</th>
                        <th>Tanggal Approve</th>
                        <th>Nama Cabang</th>
                        <th>Pemohon</th>
                        <th class="text-right">Tenor</th>
                        <th class="text-right">Nominal Pinjaman</th>
                    </tr>
                </#if>
            </thead>
            <tbody></tbody>
        </table>
    </div>
</div>

<script>
(function() {
    Chart.register(ChartDataLabels);

    const mode = "${mode}";
    const chartData = ${chartJson};
    const tableData = ${tableJson};
    const totalPinjaman = Number(${kpiTotalPinjaman?c}) || 0;
    const sisaPinjaman = Number(${kpiSisaPinjaman?c}) || 0;

    const fmtRp = function(num) {
        return "Rp " + Number(num || 0).toLocaleString("id-ID");
    };

    document.getElementById("kpiTotal").innerText = fmtRp(totalPinjaman);
    const elSisa = document.getElementById("kpiSisa");
    if (elSisa) elSisa.innerText = fmtRp(sisaPinjaman);

    // Render Table
    const tbody = document.querySelector("#losTable tbody");
    if (tableData.length === 0) {
        const colSpan = mode === "USER" ? 5 : 6;
        tbody.innerHTML = '<tr><td colspan="' + colSpan + '" style="text-align:center; color:#94a3b8;">Belum ada data pinjaman APPROVED.</td></tr>';
    } else {
        tableData.forEach(function(row) {
            const tr = document.createElement("tr");
            if (mode === "USER") {
                tr.innerHTML =
                    '<td>' + row.no_aplikasi + '</td>' +
                    '<td>' + row.tanggal + '</td>' +
                    '<td class="text-right">' + fmtRp(row.plafon) + '</td>' +
                    '<td>' + row.tenor + ' Bln (Berjalan: ' + row.bulan_berjalan + ' Bln)</td>' +
                    '<td class="text-right"><strong>' + fmtRp(row.sisa_pinjaman) + '</strong></td>';
            } else {
                tr.innerHTML =
                    '<td>' + row.no_aplikasi + '</td>' +
                    '<td>' + row.tanggal + '</td>' +
                    '<td>' + row.cabang + '</td>' +
                    '<td>' + row.nama_pemohon + '</td>' +
                    '<td class="text-right">' + row.tenor + ' Bln</td>' +
                    '<td class="text-right"><strong>' + fmtRp(row.plafon) + '</strong></td>';
            }
            tbody.appendChild(tr);
        });
    }

    // Siapkan Label & Nilai untuk Pie Chart
    const palette = ['#2563eb', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#ec4899', '#14b8a6'];
    let pieLabels = [];
    let pieValues = [];
    let pieColors = [];

    if (mode === "USER") {
        const sudahDibayar = Math.max(totalPinjaman - sisaPinjaman, 0);
        pieLabels = ['Sudah Terbayar', 'Sisa Pinjaman'];
        pieValues = [sudahDibayar, sisaPinjaman];
        pieColors = ['#10b981', '#f59e0b'];
    } else if (mode === "BRANCH_MANAGER") {
        pieLabels = chartData.map(function(d) { return d.bulan; });
        pieValues = chartData.map(function(d) { return Number(d.total) || 0; });
        pieColors = pieLabels.map(function(_, i) { return palette[i % palette.length]; });
    } else {
        // Mode ADMIN: Akumulasi per Cabang (dan tampilkan persentase kontribusi tiap cabang)
        const branchMap = {};
        chartData.forEach(function(d) {
            const key = d.cabang || 'Tanpa Cabang';
            branchMap[key] = (branchMap[key] || 0) + (Number(d.total) || 0);
        });
        pieLabels = Object.keys(branchMap);
        pieValues = Object.values(branchMap);
        pieColors = pieLabels.map(function(_, i) { return palette[i % palette.length]; });
    }

    const ctx = document.getElementById("losChart").getContext("2d");
    new Chart(ctx, {
        type: 'pie',
        data: {
            labels: pieLabels,
            datasets: [{
                data: pieValues,
                backgroundColor: pieColors,
                borderWidth: 2,
                borderColor: '#ffffff'
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: {
                    position: 'bottom',
                    labels: { padding: 16, font: { size: 13 } }
                },
                tooltip: {
                    callbacks: {
                        label: function(context) {
                            const val = Number(context.raw) || 0;
                            const sum = context.dataset.data.reduce(function(a, b) { return a + b; }, 0);
                            const pct = sum > 0 ? ((val / sum) * 100).toFixed(1) : 0;
                            return ' ' + context.label + ': ' + fmtRp(val) + ' (' + pct + '%)';
                        }
                    }
                },
                datalabels: {
                    color: '#ffffff',
                    font: { weight: 'bold', size: 14 },
                    formatter: function(value, context) {
                        const sum = context.dataset.data.reduce(function(a, b) { return a + b; }, 0);
                        if (!sum || value <= 0) return '';
                        const pct = ((value / sum) * 100).toFixed(1);
                        return pct + '%';
                    }
                }
            }
        }
    });
})();
</script>