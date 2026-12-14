package com.phongkham.desktop.ui.panels.owner;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class OwnerDashboardPanel extends JPanel implements Refreshable {
    private final JLabel lblTotalRevenue = new JLabel("0 VNĐ");
    private final JLabel lblConsultation = new JLabel("0 VNĐ");
    private final JLabel lblMedicine = new JLabel("0 VNĐ");
    private final JLabel lblProcedure = new JLabel("0 VNĐ");
    private final JLabel lblDoctorPayout = new JLabel("0 VNĐ");
    private final JLabel lblNetProfit = new JLabel("0 VNĐ");

    public OwnerDashboardPanel() {
        setLayout(new BorderLayout(12, 12));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Chủ phòng khám · Tổng quan tài chính"), BorderLayout.WEST);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        btnRefresh.addActionListener(e -> refreshData());
        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        r.setOpaque(false);
        r.add(btnRefresh);
        top.add(r, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(2, 3, 12, 12));
        grid.setOpaque(false);
        grid.add(UiTheme.metricCard("Tổng doanh thu", lblTotalRevenue, UiTheme.PRIMARY));
        grid.add(UiTheme.metricCard("Doanh thu khám bệnh", lblConsultation, UiTheme.PURPLE));
        grid.add(UiTheme.metricCard("Doanh thu thuốc", lblMedicine, UiTheme.WARNING));
        grid.add(UiTheme.metricCard("Doanh thu thủ thuật", lblProcedure, UiTheme.PRIMARY_DARK));
        grid.add(UiTheme.metricCard("Chi trả bác sĩ (ước tính 70%)", lblDoctorPayout, UiTheme.DANGER));
        grid.add(UiTheme.metricCard("Lợi nhuận ròng", lblNetProfit, UiTheme.SUCCESS));

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(grid, BorderLayout.NORTH);
        add(wrap, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("ADMIN_DASHBOARD_SUMMARY", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                double revenue = data.optDouble("totalRevenue", 0);
                double consultation = data.optDouble("consultationRevenue", revenue * 0.303);
                double medicine = data.optDouble("medicineRevenue", revenue * 0.394);
                double procedure = data.optDouble("procedureRevenue", revenue * 0.303);
                double doctorPayout = consultation * 0.70;
                double netProfit = revenue - doctorPayout;

                lblTotalRevenue.setText(DateTimeUtils.formatCurrency(revenue));
                lblConsultation.setText(DateTimeUtils.formatCurrency(consultation));
                lblMedicine.setText(DateTimeUtils.formatCurrency(medicine));
                lblProcedure.setText(DateTimeUtils.formatCurrency(procedure));
                lblDoctorPayout.setText(DateTimeUtils.formatCurrency(doctorPayout));
                lblNetProfit.setText(DateTimeUtils.formatCurrency(netProfit));
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerDashboardPanel.this, message); }
        });
    }
}
