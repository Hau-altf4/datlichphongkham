package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.models.AuditLog;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;

public class AdminAuditLogsPanel extends JPanel implements Refreshable {
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Thời gian", "Người dùng", "Vai trò", "Hành động", "Chi tiết"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AdminAuditLogsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Nhật ký kiểm toán (Audit Logs)"), BorderLayout.WEST);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        btnRefresh.addActionListener(e -> refreshData());
        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        r.setOpaque(false);
        r.add(btnRefresh);
        top.add(r, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("GET_AUDIT_LOGS", new JSONObject(), new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                List<AuditLog> logs = ClinicSocketService.readAuditLogs(response.optJSONArray("data"));
                model.setRowCount(0);
                for (AuditLog log : logs) {
                    model.addRow(new Object[]{
                            log.getId(), log.getTimestamp(), log.getUserName(),
                            log.getUserRole(), log.getAction(), log.getDetails()
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(AdminAuditLogsPanel.this, message); }
        });
    }
}
