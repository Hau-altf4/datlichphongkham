package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class AdminDashboardPanel extends JPanel implements Refreshable {
    private final JLabel lblRevenue = new JLabel("0 VNĐ");
    private final JLabel lblTotal = new JLabel("0");
    private final JLabel lblCompleted = new JLabel("0");
    private final JLabel lblCancelled = new JLabel("0");
    private final JLabel lblNoShow = new JLabel("0");
    private final JTextArea txtHealth = new JTextArea(10, 40);

    public AdminDashboardPanel() {
        setLayout(new BorderLayout(12, 12));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Quản trị viên · Tổng quan & Báo cáo hệ thống"), BorderLayout.WEST);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        btnRefresh.addActionListener(e -> refreshData());
        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        r.setOpaque(false);
        r.add(btnRefresh);
        top.add(r, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(1, 5, 10, 10));
        cards.setOpaque(false);
        cards.add(UiTheme.metricCard("Tổng doanh thu", lblRevenue, UiTheme.SUCCESS));
        cards.add(UiTheme.metricCard("Tổng lịch hẹn", lblTotal, UiTheme.PRIMARY));
        cards.add(UiTheme.metricCard("Đã hoàn thành", lblCompleted, UiTheme.PURPLE));
        cards.add(UiTheme.metricCard("Đã hủy", lblCancelled, UiTheme.WARNING));
        cards.add(UiTheme.metricCard("Vắng mặt", lblNoShow, UiTheme.DANGER));

        JPanel healthCard = UiTheme.cardPanel();
        healthCard.setLayout(new BorderLayout(6, 6));
        healthCard.add(UiTheme.subTitle("Chỉ số vận hành TCP Server (SYSTEM_HEALTH)"), BorderLayout.NORTH);
        txtHealth.setEditable(false);
        txtHealth.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 12));
        healthCard.add(new JScrollPane(txtHealth), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(cards, BorderLayout.NORTH);
        center.add(healthCard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("ADMIN_DASHBOARD_SUMMARY", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                lblRevenue.setText(DateTimeUtils.formatCurrency(data.optDouble("totalRevenue", 0)));
                lblTotal.setText(String.valueOf(data.optInt("totalAppointments", 0)));
                lblCompleted.setText(String.valueOf(data.optInt("completedAppointments", 0)));
                lblCancelled.setText(String.valueOf(data.optInt("cancelledAppointments", 0)));
                lblNoShow.setText(String.valueOf(data.optInt("noShowAppointments", 0)));
            }

            @Override public void onError(String message) { UiTheme.showError(AdminDashboardPanel.this, message); }
        });

        TcpClient.sendRequest("SYSTEM_HEALTH", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject d = response.optJSONObject("data");
                txtHealth.setText(d != null ? d.toString(2) : response.toString(2));
            }

            @Override public void onError(String message) { txtHealth.setText("Không có quyền hoặc không tải được: " + message); }
        });
    }
}
