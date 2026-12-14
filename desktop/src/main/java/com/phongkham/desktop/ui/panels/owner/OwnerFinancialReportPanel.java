package com.phongkham.desktop.ui.panels.owner;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class OwnerFinancialReportPanel extends JPanel implements Refreshable {
    private final JLabel lblRevenue = new JLabel("0 VNĐ");
    private final JLabel lblDoctorPayout = new JLabel("0 VNĐ");
    private final JLabel lblNetProfit = new JLabel("0 VNĐ");
    private final JLabel lblCompleted = new JLabel("0 ca");
    private final JLabel lblCancelled = new JLabel("0 ca");
    private final JLabel lblNoShow = new JLabel("0 ca");
    private final JTextArea txtReportPreview = new JTextArea(12, 40);

    public OwnerFinancialReportPanel() {
        setLayout(new BorderLayout(12, 12));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Báo cáo tài chính & Truyền File TCP"), BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnDownload = UiTheme.primaryButton("Tải báo cáo từ Server TCP");
        JButton btnUpload = UiTheme.successButton("Upload File lên Server TCP");
        btns.add(btnRefresh);
        btns.add(btnDownload);
        btns.add(btnUpload);
        top.add(btns, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(2, 3, 10, 10));
        cards.setOpaque(false);
        cards.add(UiTheme.metricCard("Tổng doanh thu", lblRevenue, UiTheme.PRIMARY));
        cards.add(UiTheme.metricCard("Chi trả bác sĩ", lblDoctorPayout, UiTheme.DANGER));
        cards.add(UiTheme.metricCard("Lợi nhuận ròng", lblNetProfit, UiTheme.SUCCESS));
        cards.add(UiTheme.metricCard("Ca đã hoàn thành", lblCompleted, UiTheme.PURPLE));
        cards.add(UiTheme.metricCard("Ca đã hủy", lblCancelled, UiTheme.WARNING));
        cards.add(UiTheme.metricCard("Ca vắng mặt", lblNoShow, UiTheme.TEXT_MUTED));

        JPanel previewCard = UiTheme.cardPanel();
        previewCard.setLayout(new BorderLayout(6, 6));
        previewCard.add(UiTheme.subTitle("Chi tiết cơ cấu doanh thu & Nội dung file tải qua TCP"), BorderLayout.NORTH);
        txtReportPreview.setEditable(false);
        txtReportPreview.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 12));
        previewCard.add(new JScrollPane(txtReportPreview), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(cards, BorderLayout.NORTH);
        center.add(previewCard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnDownload.addActionListener(e -> downloadReport());
        btnUpload.addActionListener(e -> uploadFile());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("ADMIN_DASHBOARD_SUMMARY", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                lblCompleted.setText(data.optInt("completedAppointments", 0) + " ca");
                lblCancelled.setText(data.optInt("cancelledAppointments", 0) + " ca");
                lblNoShow.setText(data.optInt("noShowAppointments", 0) + " ca");

                double total = data.optDouble("totalRevenue", 0);
                double consult = data.optDouble("consultationRevenue", total * 0.303);
                double med = data.optDouble("medicineRevenue", total * 0.394);
                double proc = data.optDouble("procedureRevenue", total * 0.303);
                double payout = consult * 0.70;
                double net = total - payout;

                lblRevenue.setText(DateTimeUtils.formatCurrency(total));
                lblDoctorPayout.setText(DateTimeUtils.formatCurrency(payout));
                lblNetProfit.setText(DateTimeUtils.formatCurrency(net));

                txtReportPreview.setText(
                        "CƠ CẤU DOANH THU PHÒNG KHÁM LÊ LỢI:\n"
                                + "  • Tiền khám bệnh Cơ Xương Khớp (30.3%): " + DateTimeUtils.formatCurrency(consult) + "\n"
                                + "  • Tiền thuốc điều trị (39.4%):           " + DateTimeUtils.formatCurrency(med) + "\n"
                                + "  • Tiền thủ thuật & trị liệu (30.3%):     " + DateTimeUtils.formatCurrency(proc) + "\n"
                );
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerFinancialReportPanel.this, message); }
        });
    }

    private void downloadReport() {
        File dir = new File("desktop/tcp_downloads");
        TcpClient.downloadFile("DOWNLOAD_REPORT_FILE", new JSONObject(), dir, new TcpClient.FileCallback() {
            @Override
            public void onSuccess(File file) {
                try {
                    String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    txtReportPreview.setText("Đã nhận FILE qua TCP Socket:\n"
                            + "Đường dẫn: " + file.getAbsolutePath() + " (" + file.length() + " bytes)\n\n" + content);
                } catch (Exception ex) {
                    UiTheme.showInfo(OwnerFinancialReportPanel.this, "Đã tải về: " + file.getAbsolutePath());
                }
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerFinancialReportPanel.this, message); }
        });
    }

    private void uploadFile() {
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            TcpClient.uploadFile("UPLOAD_CLINIC_FILE", file.getName(), bytes, new TcpClient.ResponseCallback() {
                @Override public void onSuccess(JSONObject response) {
                    UiTheme.showInfo(OwnerFinancialReportPanel.this,
                            "Đã tải lên Server TCP thành công: " + file.getName() + " (" + bytes.length + " bytes)");
                }
                @Override public void onError(String message) {
                    UiTheme.showError(OwnerFinancialReportPanel.this, message);
                }
            });
        } catch (Exception ex) {
            UiTheme.showError(this, "Không đọc được file: " + ex.getMessage());
        }
    }
}
