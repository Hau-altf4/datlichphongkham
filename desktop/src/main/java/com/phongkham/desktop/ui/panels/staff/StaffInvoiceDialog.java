package com.phongkham.desktop.ui.panels.staff;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class StaffInvoiceDialog extends JDialog {
    private static final String[] METHODS = {"CASH", "TRANSFER", "CARD"};
    private final Appointment appointment;
    private final Runnable onUpdated;

    private final JLabel lblConsultation = new JLabel("0 ₫");
    private final JLabel lblService = new JLabel("0 ₫");
    private final JLabel lblTotal = new JLabel("0 ₫");
    private final JLabel lblStatus = new JLabel("-");
    private final JComboBox<String> cboMethod = UiTheme.comboBox(new String[]{"Tiền mặt", "Chuyển khoản", "Thẻ"});
    private final JButton btnReceipts = UiTheme.secondaryButton("Xem biên nhận");
    private final JButton btnSubmit = UiTheme.primaryButton("Đang tải...");

    private String status;
    private JSONObject invoice;
    private long outstanding;

    public StaffInvoiceDialog(Frame owner, Appointment appointment, Runnable onUpdated) {
        super(owner, "Hóa đơn & Thanh toán — " + appointment.getAppointmentCode(), true);
        this.appointment = appointment;
        this.onUpdated = onUpdated;

        setSize(520, 340);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        root.setBackground(UiTheme.BG_CARD);

        JLabel header = UiTheme.subTitle("Bệnh nhân: " + appointment.getPatientName() + " · BS: " + appointment.getDoctorName());
        root.add(header, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(5, 2, 8, 8));
        grid.setOpaque(false);
        grid.add(new JLabel("Tiền khám:")); grid.add(lblConsultation);
        grid.add(new JLabel("Dịch vụ CLS:")); grid.add(lblService);
        grid.add(new JLabel("Tổng cộng / Còn phải thu:")); grid.add(lblTotal);
        grid.add(new JLabel("Trạng thái hóa đơn:")); grid.add(lblStatus);
        grid.add(new JLabel("Phương thức thanh toán:")); grid.add(cboMethod);
        root.add(grid, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnClose = UiTheme.secondaryButton("Đóng");
        btnClose.addActionListener(e -> dispose());
        footer.add(btnReceipts);
        footer.add(btnSubmit);
        footer.add(btnClose);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        btnReceipts.addActionListener(e -> showReceipts());
        btnSubmit.addActionListener(e -> {
            if ("DRAFT".equals(status)) request("INVOICE_CREATE");
            else if (canCollect()) collectPayment(METHODS[cboMethod.getSelectedIndex()]);
        });

        request("INVOICE_GET");
    }

    private void request(String action) {
        btnSubmit.setEnabled(false);
        ClinicSocketService.appointmentAction(action, appointment.getId(), null, null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject data = response.optJSONObject("data");
                if (data != null) showInvoice(data);
                JSONObject receipt = response.optJSONObject("receipt");
                if (receipt != null) showReceipt(receipt);
                if (onUpdated != null) onUpdated.run();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(StaffInvoiceDialog.this, message);
                btnSubmit.setEnabled("DRAFT".equals(status) || canCollect());
            }
        });
    }

    private boolean canCollect() {
        return "ISSUED".equals(status) || "PARTIAL".equals(status);
    }

    private void showInvoice(JSONObject inv) {
        this.invoice = inv;
        this.status = inv.optString("status");
        this.outstanding = inv.optLong("outstanding");
        lblConsultation.setText(DateTimeUtils.formatCurrencyVndSymbol(inv.optLong("consultationFee")));
        lblService.setText(DateTimeUtils.formatCurrencyVndSymbol(inv.optLong("serviceFee")));
        lblTotal.setText(DateTimeUtils.formatCurrencyVndSymbol(inv.optLong("total"))
                + " · Còn thu: " + DateTimeUtils.formatCurrencyVndSymbol(outstanding));
        lblStatus.setText(status);

        JSONArray receipts = inv.optJSONArray("receipts");
        btnReceipts.setEnabled(receipts != null && receipts.length() > 0);
        cboMethod.setEnabled(canCollect());
        btnSubmit.setEnabled("DRAFT".equals(status) || canCollect());
        if ("PAID".equals(status)) {
            btnSubmit.setText("Đã thanh toán đủ");
        } else {
            btnSubmit.setText("DRAFT".equals(status) ? "Lập hóa đơn" : "Ghi nhận thanh toán");
        }
    }

    private void collectPayment(String method) {
        JTextField txtAmount = UiTheme.textField(14);
        txtAmount.setText(String.valueOf(outstanding));
        JTextField txtRef = UiTheme.textField(18);
        JCheckBox chkConfirmed = new JCheckBox("Đã đối soát và nhận được chuyển khoản");
        JPanel p = new JPanel(new GridLayout("TRANSFER".equals(method) ? 3 : 1, 2, 8, 6));
        p.add(new JLabel("Số tiền thu (VNĐ):")); p.add(txtAmount);
        if ("TRANSFER".equals(method)) {
            p.add(new JLabel("Mã tham chiếu:")); p.add(txtRef);
            p.add(new JLabel("Xác nhận:")); p.add(chkConfirmed);
        }
        if (JOptionPane.showConfirmDialog(this, p, "Ghi nhận thanh toán", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        JSONObject data = new JSONObject();
        data.put("appointmentId", appointment.getId());
        data.put("method", method);
        data.put("amount", txtAmount.getText().trim());
        data.put("reference", txtRef.getText().trim());
        data.put("confirmed", chkConfirmed.isSelected());

        btnSubmit.setEnabled(false);
        TcpClient.sendRequest("PAYMENT_CREATE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject dataObj = response.optJSONObject("data");
                if (dataObj != null) showInvoice(dataObj);
                JSONObject receipt = response.optJSONObject("receipt");
                if (receipt != null) showReceipt(receipt);
                if (onUpdated != null) onUpdated.run();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(StaffInvoiceDialog.this, message);
                request("INVOICE_GET");
            }
        });
    }

    private void showReceipts() {
        JSONArray receipts = invoice == null ? null : invoice.optJSONArray("receipts");
        if (receipts == null || receipts.length() == 0) return;
        String[] names = new String[receipts.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject r = receipts.optJSONObject(i);
            names[i] = r.optString("paymentCode") + " · " + DateTimeUtils.formatCurrencyVndSymbol(r.optLong("amount"));
        }
        JComboBox<String> cbo = UiTheme.comboBox(names);
        if (JOptionPane.showConfirmDialog(this, cbo, "Chọn biên nhận", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        showReceipt(receipts.optJSONObject(cbo.getSelectedIndex()));
    }

    private void showReceipt(JSONObject receipt) {
        String id = receipt.optString("paymentCode");
        String text = "Phòng khám Lê Lợi\nBiên nhận: " + id
                + "\nLượt khám: " + appointment.getAppointmentCode()
                + "\nSố tiền đã thu: " + DateTimeUtils.formatCurrencyVndSymbol(receipt.optLong("amount"))
                + "\nPhương thức: " + receipt.optString("method")
                + "\nThời điểm: " + receipt.optString("paidAt")
                + (receipt.optLong("refunded") > 0 ? "\nĐã hoàn: " + DateTimeUtils.formatCurrencyVndSymbol(receipt.optLong("refunded")) : "");
        int pick = JOptionPane.showOptionDialog(this, text, "Biên nhận thanh toán",
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                new String[]{"Lưu biên nhận (.txt)", "Đề nghị hoàn tiền", "Đóng"}, "Đóng");
        if (pick == 0) {
            JFileChooser fc = new JFileChooser();
            fc.setSelectedFile(new File("bien-nhan-" + id + ".txt"));
            if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                try {
                    Files.write(fc.getSelectedFile().toPath(), text.getBytes(StandardCharsets.UTF_8));
                    UiTheme.showInfo(this, "Đã lưu biên nhận.");
                } catch (Exception ex) {
                    UiTheme.showError(this, ex.getMessage());
                }
            }
        } else if (pick == 1) {
            requestRefund(receipt);
        }
    }

    private void requestRefund(JSONObject receipt) {
        JTextField amount = UiTheme.textField(14);
        JTextField evidence = UiTheme.textField(18);
        JTextField reason = UiTheme.textField(18);
        JPanel p = new JPanel(new GridLayout(3, 2, 8, 6));
        p.add(new JLabel("Số tiền hoàn (VNĐ):")); p.add(amount);
        p.add(new JLabel("Mã chứng từ:")); p.add(evidence);
        p.add(new JLabel("Lý do:")); p.add(reason);
        if (JOptionPane.showConfirmDialog(this, p, "Đề nghị điều chỉnh thanh toán",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        JSONObject data = new JSONObject();
        data.put("paymentId", receipt.optInt("id"));
        data.put("amount", amount.getText().trim());
        data.put("evidence", evidence.getText().trim());
        data.put("reason", reason.getText().trim());
        TcpClient.sendRequest("PAYMENT_ADJUSTMENT_REQUEST", data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject r) { UiTheme.showInfo(StaffInvoiceDialog.this, "Đã gửi phê duyệt hoàn tiền."); }
            @Override public void onError(String m) { UiTheme.showError(StaffInvoiceDialog.this, m); }
        });
    }
}
