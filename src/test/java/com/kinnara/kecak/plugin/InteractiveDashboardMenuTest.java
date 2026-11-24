package com.kinnara.kecak.plugin;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.joget.apps.app.service.AppUtil;
import org.joget.commons.util.LogUtil;
import org.joget.plugin.base.PluginManager;
import org.json.JSONArray;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;

public class InteractiveDashboardMenuTest {

    private InteractiveDashboardMenu menu;
    private ApplicationContext mockAppContext;
    private PluginManager mockPluginManager;
    private DataSource mockDataSource;
    private Connection mockConnection;

    @Before
    public void setUp() throws Exception {
        menu = new InteractiveDashboardMenu();
        mockAppContext = mock(ApplicationContext.class);
        mockPluginManager = mock(PluginManager.class);
        mockDataSource = mock(DataSource.class);
        mockConnection = mock(Connection.class);

        when(mockAppContext.getBean("pluginManager")).thenReturn(mockPluginManager);
        when(mockAppContext.getBean("setupDataSource")).thenReturn(mockDataSource);
        when(mockDataSource.getConnection()).thenReturn(mockConnection);
    }

    @Test
    public void testPluginMetadata() {
        assertEquals("Kinnara Interactive Dashboard", menu.getName());
        assertEquals("1.0.0", menu.getVersion());
        assertEquals("Kinnara Custom", menu.getCategory());
        assertEquals("Kinnara Interactive Dashboard", menu.getLabel());
        assertEquals("com.kinnara.kecak.plugin.InteractiveDashboardMenu", menu.getClassName());
        assertTrue(menu.isHomePageSupported());
        assertNull(menu.getDecoratedMenu());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testGetRenderPage_SuksesMemuatSemuaData() throws Exception {
        PreparedStatement psCount = mock(PreparedStatement.class);
        ResultSet rsCount = mock(ResultSet.class);

        PreparedStatement psMonth = mock(PreparedStatement.class);
        ResultSet rsMonth = mock(ResultSet.class);

        PreparedStatement psPerson = mock(PreparedStatement.class);
        ResultSet rsPerson = mock(ResultSet.class);

        PreparedStatement psRecent = mock(PreparedStatement.class);
        ResultSet rsRecent = mock(ResultSet.class);

        when(mockConnection.prepareStatement(anyString()))
                .thenReturn(psCount, psMonth, psPerson, psRecent);

        // 1. Mock hasil query COUNT
        when(psCount.executeQuery()).thenReturn(rsCount);
        when(rsCount.next()).thenReturn(true);
        when(rsCount.getInt("jml")).thenReturn(15);

        // 2. Mock hasil query Chart Bulanan
        when(psMonth.executeQuery()).thenReturn(rsMonth);
        when(rsMonth.next()).thenReturn(true, true, false);
        when(rsMonth.getString("bulan")).thenReturn("Okt", "Nov");
        when(rsMonth.getDouble("total")).thenReturn(4500000.0, 8150000.0);

        // 3. Mock hasil query Donut Chart per Person
        when(psPerson.executeQuery()).thenReturn(rsPerson);
        when(rsPerson.next()).thenReturn(true, false);
        when(rsPerson.getString("nama")).thenReturn("Moch Richki");
        when(rsPerson.getDouble("total")).thenReturn(12650000.0);

        // 4. Mock hasil query Recent Transactions
        when(psRecent.executeQuery()).thenReturn(rsRecent);
        when(rsRecent.next()).thenReturn(true, false);
        when(rsRecent.getTimestamp("dateCreated")).thenReturn(Timestamp.valueOf("2026-11-23 09:30:00"));
        when(rsRecent.getString("nama")).thenReturn("Moch Richki");
        when(rsRecent.getString("kategori")).thenReturn("Transport");
        when(rsRecent.getDouble("nominal")).thenReturn(450000.0);
        when(rsRecent.getString("status")).thenReturn("Approved");

        // Tangkap dataModel yang dikirim ke FreeMarker menggunakan doAnswer
        final Map<String, Object> capturedModel = new HashMap<>();
        doAnswer(invocation -> {
            Map<String, Object> arg = (Map<String, Object>) invocation.getArgument(0);
            capturedModel.putAll(arg);
            return "<html>Dashboard OK</html>";
        }).when(mockPluginManager).getPluginFreeMarkerTemplate(
                anyMap(), anyString(), eq("/templates/dashboard.ftl"), isNull());

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            Map<String, Object> props = new HashMap<>();
            props.put("tableName", "app_fd_reimbursement");
            props.put("colNominal", "c_nominal");
            props.put("colKategori", "c_kategori");
            props.put("colStatus", "c_status");
            menu.setProperties(props);

            String html = menu.getRenderPage();
            assertEquals("<html>Dashboard OK</html>", html);

            // Validasi isi dataModel
            assertEquals(15, capturedModel.get("pendingCount"));

            JSONArray monthlyJson = new JSONArray(capturedModel.get("monthlyJson").toString());
            assertEquals(2, monthlyJson.length());
            assertEquals("Okt", monthlyJson.getJSONObject(0).getString("bulan"));
            assertEquals(8150000.0, monthlyJson.getJSONObject(1).getDouble("total"), 0.01);

            JSONArray personJson = new JSONArray(capturedModel.get("personJson").toString());
            assertEquals(1, personJson.length());
            assertEquals("Moch Richki", personJson.getJSONObject(0).getString("nama"));

            JSONArray recentJson = new JSONArray(capturedModel.get("recentJson").toString());
            assertEquals(1, recentJson.length());
            assertEquals("23 Nov 2026", recentJson.getJSONObject(0).getString("tanggal"));
            assertEquals("Transport", recentJson.getJSONObject(0).getString("kategori"));
            assertEquals("Approved", recentJson.getJSONObject(0).getString("status"));
        }
    }

    @Test
    public void testGetRenderPage_KolomKategoriDanStatusKosong_GunakanNilaiDefault() throws Exception {
        PreparedStatement psGeneric = mock(PreparedStatement.class);
        ResultSet rsEmpty = mock(ResultSet.class);
        final List<String> executedSqls = new ArrayList<>();

        doAnswer(invocation -> {
            executedSqls.add((String) invocation.getArgument(0));
            return psGeneric;
        }).when(mockConnection).prepareStatement(anyString());

        when(psGeneric.executeQuery()).thenReturn(rsEmpty);
        when(rsEmpty.next()).thenReturn(false);
        when(mockPluginManager.getPluginFreeMarkerTemplate(anyMap(), anyString(), anyString(), isNull()))
                .thenReturn("<html>Default Fallback</html>");

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            Map<String, Object> props = new HashMap<>();
            props.put("tableName", "app_fd_reimbursement");
            props.put("colNominal", "c_nominal");
            props.put("colKategori", "");
            props.put("colStatus", "");
            menu.setProperties(props);

            menu.getRenderPage();

            assertEquals(4, executedSqls.size());
            String recentSql = executedSqls.get(3);
            assertTrue(recentSql.contains("'Reimbursement' as kategori"));
            assertTrue(recentSql.contains("'Submitted' as status"));
        }
    }

    @Test
    public void testGetRenderPage_SaatDatabaseError_TidakCrashDanTetapRender() throws Exception {
        when(mockDataSource.getConnection()).thenThrow(new SQLException("Koneksi DB terputus"));
        when(mockPluginManager.getPluginFreeMarkerTemplate(anyMap(), anyString(), anyString(), isNull()))
                .thenReturn("<html>Empty Safe Render</html>");

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class);
             MockedStatic<LogUtil> mockedLogUtil = mockStatic(LogUtil.class)) {

            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            Map<String, Object> props = new HashMap<>();
            props.put("tableName", "app_fd_reimbursement");
            props.put("colNominal", "c_nominal");
            menu.setProperties(props);

            String result = menu.getRenderPage();
            assertEquals("<html>Empty Safe Render</html>", result);

            mockedLogUtil.verify(() -> LogUtil.error(
                    eq(menu.getClassName()), any(SQLException.class), contains("Error memuat data")));
        }
    }
}