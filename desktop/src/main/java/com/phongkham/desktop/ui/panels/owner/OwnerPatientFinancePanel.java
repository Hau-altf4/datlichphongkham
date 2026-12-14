package com.phongkham.desktop.ui.panels.owner;

import com.phongkham.desktop.models.Invoice;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OwnerPatientFinancePanel extends JPanel implements Refreshable {
    private final JLabel lblCollected = new JLabel("0 VNĐ");
    private final JLabel lblUnpaid = new JLabel("0 VNĐ");
    private final JTextField txtSearch = UiTheme.textField(18);
    private final JComboBox<String> cboFilter = UiTheme.comboBox(new String[]{"Tất cả", "Đã thanh toán", "Chưa thanh toán"});

    private final List<Invoice> allInvoices = new ArrayList<>();
    private final List<Invoice> displayInvoices = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã phiếu", "Bệnh nhân", "Khám", "Thuốc", "Thủ thuật", "Tổng tiền", "Trạng thái", "Ngày"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public OwnerPatientFinancePanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Viện phí & Công nợ bệnh nhân"), BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(1, 2, 12, 10));
        cards.setOpaque(false);
        cards.add(UiTheme.metricCard("Đã thu", lblCollected, UiTheme.SUCCESS));
        cards.add(UiTheme.metricCard("Chưa thanh toán (Công nợ)", lblUnpaid, UiTheme.DANGER));
        top.add(cards, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setOpaque(false);
        controls.add(new JLabel("Tìm BN / Mã:"));
        controls.add(txtSearch);
        controls.add(new JLabel("Trạng thái:"));
        controls.add(cboFilter);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnCollect = UiTheme.successButton("Thu tiền hóa đơn đang chọn");
        controls.add(btnRefresh);
        controls.add(btnCollect);
        top.add(controls, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        cboFilter.addActionListener(e -> applyFilter());
        btnRefresh.addActionListener(e -> refreshData());
        btnCollect.addActionListener(e -> collectSelected());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("OWNER_INVOICE_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                allInvoices.clear();
                allInvoices.addAll(ClinicSocketService.readInvoices(response.optJSONArray("data")));
                lblCollected.setText(DateTimeUtils.formatCurrency(response.optDouble("collected", 0)));
                lblUnpaid.setText(DateTimeUtils.formatCurrency(response.optDouble("unpaid", 0)));
                applyFilter();
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerPatientFinancePanel.this, message); }
        });
    }

    private void applyFilter() {
        String q = txtSearch.getText().trim().toLowerCase(Locale.ROOT);
        int idx = cboFilter.getSelectedIndex();
        displayInvoices.clear();
        model.setRowCount(0);
        for (Invoice inv : allInvoices) {
            if (idx == 1 && !Invoice.STATUS_PAID.equals(inv.getStatus())) continue;
            if (idx == 2 && Invoice.STATUS_PAID.equals(inv.getStatus())) continue;
            boolean match = q.isEmpty()
                    || (inv.getPatientName() != null && inv.getPatientName().toLowerCase(Locale.ROOT).contains(q))
                    || (inv.getAppointmentCode() != null && inv.getAppointmentCode().toLowerCase(Locale.ROOT).contains(q));
            if (!match) continue;
            displayInvoices.add(inv);
            model.addRow(new Object[]{
                    inv.getAppointmentCode(),
                    inv.getPatientName(),
                    DateTimeUtils.formatCurrency(inv.getConsultationFee()),
                    DateTimeUtils.formatCurrency(inv.getMedicineFee()),
                    DateTimeUtils.formatCurrency(inv.getTestFee()),
                    DateTimeUtils.formatCurrency(inv.getTotalAmount()),
                    Invoice.STATUS_PAID.equals(inv.getStatus()) ? "ĐÃ THANH TOÁN" : "CHƯA THANH TOÁN",
                    inv.getCreatedAt()
            });
        }
    }

    private void collectSelected() {
        int r = table.getSelectedRow();
        if (r < 0 || r >= displayInvoices.size()) {
            UiTheme.showError(this, "Vui lòng chọn một hóa đơn.");
            return;
        }
        Invoice inv = displayInvoices.get(r);
        if (Invoice.STATUS_PAID.equals(inv.getStatus())) {
            UiTheme.showInfo(this, "Hóa đơn này đã thanh toán.");
            return;
        }
        if (!UiTheme.confirm(this, "Thu tiền viện phí",
                "Xác nhận đã thu " + DateTimeUtils.formatCurrency(inv.getTotalAmount())
                        + " từ bệnh nhân " + inv.getPatientName() + "?")) return;
        JSONObject req = new JSONObject();
        req.put("appointmentId", inv.getAppointmentId());
        TcpClient.sendRequest("OWNER_INVOICE_COLLECT", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(OwnerPatientFinancePanel.this, "Đã thu tiền thành công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(OwnerPatientFinancePanel.this, message); }
        });
    }
}
