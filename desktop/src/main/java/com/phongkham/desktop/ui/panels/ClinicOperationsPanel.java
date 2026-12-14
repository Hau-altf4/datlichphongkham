package com.phongkham.desktop.ui.panels;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class ClinicOperationsPanel extends JPanel implements Refreshable {
    private final String role;
    private final JPanel sectionBar = new JPanel(new com.phongkham.desktop.ui.WrapLayout(FlowLayout.LEFT, 6, 6));
    private final JPanel toolbar = new JPanel(new com.phongkham.desktop.ui.WrapLayout(FlowLayout.LEFT, 8, 4));
    private final DefaultTableModel model = new DefaultTableModel() {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final List<JSONObject> currentRows = new ArrayList<>();
    private String currentAction = "";

    public ClinicOperationsPanel(SessionManager session) {
        this.role = session.getRole();
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        sectionBar.setOpaque(false);
        if (is("OWNER", "HR_MANAGER")) addSectionBtn("Nhân sự", "EMPLOYEE_LIST");
        if (is("OWNER", "OPS_MANAGER", "FACILITY", "NURSE")) {
            addSectionBtn("Cơ sở vật chất", "ASSET_LIST");
            addSectionBtn("Đề xuất vật tư", "PROPOSAL_LIST");
        }
        if (is("OWNER", "OPS_MANAGER", "ACCOUNTANT")) addSectionBtn("Bảng lương", "PAYROLL_LIST");
        if (is("ACCOUNTANT")) addSectionBtn("Đối soát chi vật tư", "PROPOSAL_LIST");
        if (is("OWNER", "ACCOUNTANT")) addSectionBtn("Điều chỉnh thanh toán", "PAYMENT_ADJUSTMENT_LIST");
        if (is("OWNER", "OPS_MANAGER")) {
            JButton btnReport = UiTheme.warningButton("Báo cáo vận hành (CSV)");
            btnReport.addActionListener(e -> chooseReport());
            sectionBar.add(btnReport);
            addSectionBtn("Danh mục dịch vụ", "CATALOG_LIST");
            addSectionBtn("Phòng khám", "ROOM_LIST");
        }
        if (is("NURSE")) addSectionBtn("Dịch vụ được chỉ định", "CLINICAL_SERVICE_QUEUE");
        if (is("OWNER")) {
            JButton btnHours = UiTheme.secondaryButton("Ngưỡng đổi/hủy lịch");
            btnHours.addActionListener(e -> showForm("CLINIC_SET_CANCELLATION_HOURS",
                    "Ngưỡng đổi hoặc hủy lịch (0–48 giờ)", "ASSET_LIST", new JSONObject(),
                    new String[]{"hours"}, new String[]{"Số giờ trước cuộc hẹn (0–48)"}));
            sectionBar.add(btnHours);
        }
        toolbar.setOpaque(false);
        JPanel header = UiTheme.pageHeader("Vận hành & Quản lý phòng khám", sectionBar, toolbar);

        add(header, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        if (!currentAction.isEmpty()) {
            loadSection(currentAction);
            return;
        }
        if (is("HR_MANAGER")) loadSection("EMPLOYEE_LIST");
        else if (is("FACILITY", "OPS_MANAGER", "NURSE")) loadSection("ASSET_LIST");
        else if (is("ACCOUNTANT")) loadSection("PAYROLL_LIST");
        else if (is("OWNER")) loadSection("PROPOSAL_LIST");
    }

    private void addSectionBtn(String label, String action) {
        JButton b = UiTheme.primaryButton(label);
        b.addActionListener(e -> loadSection(action));
        sectionBar.add(b);
    }

    private void loadSection(String action) {
        currentAction = action;
        TcpClient.sendRequest(action, null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                currentRows.clear();
                JSONArray data = response.optJSONArray("data");
                for (int i = 0; data != null && i < data.length(); i++) {
                    JSONObject row = data.optJSONObject(i);
                    if (row != null) currentRows.add(row);
                }
                rebuildToolbarAndTable(action);
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(ClinicOperationsPanel.this, message);
            }
        });
    }

    private void rebuildToolbarAndTable(String action) {
        toolbar.removeAll();
        if ("CATALOG_LIST".equals(action)) {
            JButton add = UiTheme.successButton("+ Thêm dịch vụ");
            add.addActionListener(e -> catalogForm(new JSONObject()));
            toolbar.add(add);
        } else if ("ROOM_LIST".equals(action)) {
            JButton add = UiTheme.successButton("+ Thêm phòng");
            add.addActionListener(e -> roomForm(new JSONObject()));
            toolbar.add(add);
        } else if ("EMPLOYEE_LIST".equals(action) && is("HR_MANAGER")) {
            JButton add = UiTheme.successButton("+ Đề xuất nhân sự mới");
            add.addActionListener(e -> employeeForm(new JSONObject()));
            toolbar.add(add);
        } else if ("ASSET_LIST".equals(action) && is("OPS_MANAGER", "FACILITY")) {
            JButton add = UiTheme.successButton("+ Thêm tài sản / vật tư");
            add.addActionListener(e -> showForm("ASSET_ADD", "Thêm tài sản", "ASSET_LIST", new JSONObject(),
                    new String[]{"name", "room", "quantity"}, new String[]{"Tên", "Phòng P101–P105", "Số lượng"}));
            toolbar.add(add);
        } else if ("PAYROLL_LIST".equals(action) && is("ACCOUNTANT")) {
            JButton add = UiTheme.successButton("+ Lập bảng lương");
            add.addActionListener(e -> showForm("PAYROLL_PREPARE", "Lập bảng lương", "PAYROLL_LIST", new JSONObject(),
                    new String[]{"employeeId", "from", "to"},
                    new String[]{"Mã hồ sơ nhân sự (số)", "Từ ngày dd/MM/yyyy", "Đến ngày dd/MM/yyyy"}));
            JButton choose = UiTheme.secondaryButton("Chọn nhân sự theo đơn giá ca");
            choose.addActionListener(e -> chooseEmployeeForPayroll());
            toolbar.add(add);
            toolbar.add(choose);
        }

        String actionLabel = "EMPLOYEE_LIST".equals(action) ? "Xem / xử lý nhân sự"
                : "PROPOSAL_LIST".equals(action) ? "Xử lý đề xuất vật tư"
                : "Thao tác mục đang chọn";
        JButton actBtn = UiTheme.primaryButton(actionLabel);
        actBtn.addActionListener(e -> handleSelectedRow());
        JButton refreshBtn = UiTheme.secondaryButton("Làm mới");
        refreshBtn.addActionListener(e -> loadSection(action));
        toolbar.add(actBtn);
        toolbar.add(refreshBtn);
        toolbar.revalidate();
        toolbar.repaint();

        populateTable(action);
    }

    private void populateTable(String action) {
        model.setRowCount(0);
        switch (action) {
            case "EMPLOYEE_LIST":
                model.setColumnIdentifiers(new String[]{"ID", "Họ tên", "Loại", "SĐT", "Đơn giá ca", "Tài khoản", "Trạng thái"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("fullName"), label(r.optString("employeeType")),
                            r.optString("phone"), DateTimeUtils.formatCurrency(r.optLong("shiftRate")),
                            r.optInt("accountId") > 0 ? "Đã cấp" : "Chưa cấp", label(r.optString("status"))});
                }
                break;
            case "ASSET_LIST":
                model.setColumnIdentifiers(new String[]{"ID", "Tên tài sản", "Phòng", "SL", "Trạng thái", "Bảo trì", "Ghi chú"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("name"), r.optString("room"),
                            r.optInt("quantity"), label(r.optString("status")), DateTimeUtils.formatDate(r.optString("maintenanceDueDate")), r.optString("note")});
                }
                break;
            case "PROPOSAL_LIST":
                model.setColumnIdentifiers(new String[]{"ID", "Vật tư", "SL", "Mức độ", "Lý do", "Trạng thái", "Hạn mức duyệt"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("name"), r.optInt("quantity"),
                            label(r.optString("urgency")), r.optString("reason"), label(r.optString("status")),
                            r.optLong("approvedLimit") > 0 ? DateTimeUtils.formatCurrency(r.optLong("approvedLimit")) : "-"});
                }
                break;
            case "CATALOG_LIST":
                model.setColumnIdentifiers(new String[]{"Mã", "Tên dịch vụ", "Loại", "Vùng cơ thể", "Giá (VNĐ)", "Nội bộ"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optString("code"), r.optString("name"), r.optString("type"),
                            r.optString("bodyRegion"), DateTimeUtils.formatCurrency(r.optLong("fee")),
                            r.optBoolean("inHouse") ? "Có" : "Ngoài"});
                }
                break;
            case "ROOM_LIST":
                model.setColumnIdentifiers(new String[]{"Mã phòng", "Tên phòng", "Loại", "Trạng thái", "Sức chứa"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optString("code"), r.optString("name"), r.optString("type"),
                            r.optString("status"), r.optInt("capacity")});
                }
                break;
            case "CLINICAL_SERVICE_QUEUE":
                model.setColumnIdentifiers(new String[]{"Order ID", "Tên dịch vụ", "Phòng", "Cơ sở ngoài", "Chuẩn bị"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("name"), r.optString("room"),
                            r.optString("externalProvider"), r.optBoolean("prepared") ? "Đã chuẩn bị" : "Chưa"});
                }
                break;
            case "PAYMENT_ADJUSTMENT_LIST":
                model.setColumnIdentifiers(new String[]{"ID", "Mã thanh toán", "Số tiền", "Chứng từ", "Lý do", "Trạng thái"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("paymentCode"),
                            DateTimeUtils.formatCurrency(r.optLong("amount")), r.optString("evidence"),
                            r.optString("reason"), label(r.optString("status"))});
                }
                break;
            default:
                model.setColumnIdentifiers(new String[]{"ID", "Nhân sự", "Kỳ lương", "Số ca", "Tổng chi", "Điều chỉnh", "Trạng thái"});
                for (JSONObject r : currentRows) {
                    model.addRow(new Object[]{r.optInt("id"), r.optString("name"),
                            DateTimeUtils.formatDate(r.optString("from")) + " → " + DateTimeUtils.formatDate(r.optString("to")), r.optInt("shiftCount"),
                            DateTimeUtils.formatCurrency(r.optLong("total")),
                            DateTimeUtils.formatCurrency(r.optLong("adjustment")), label(r.optString("status"))});
                }
        }
    }

    private void handleSelectedRow() {
        int idx = table.getSelectedRow();
        if (idx < 0 || idx >= currentRows.size()) {
            UiTheme.showError(this, "Vui lòng chọn một dòng trong bảng.");
            return;
        }
        JSONObject row = currentRows.get(idx);
        int id = row.optInt("id");
        switch (currentAction) {
            case "EMPLOYEE_LIST":
                if (is("OWNER") && "PENDING".equals(row.optString("status"))) {
                    int choice = JOptionPane.showOptionDialog(this,
                            "Đề xuất nhân sự: " + row.optString("fullName") + "\nVai trò: " + label(row.optString("employeeType"))
                                    + "\nSố điện thoại: " + row.optString("phone"),
                            "Quyết định nhân sự", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
                            new String[]{"Duyệt", "Không duyệt"}, "Duyệt");
                    if (choice == 0) employeeDecision(id, true);
                    else if (choice == 1) employeeDecision(id, false);
                } else if (is("OWNER") && "REJECTED".equals(row.optString("status"))) {
                    UiTheme.showInfo(this, "Đề xuất nhân sự này không được duyệt.");
                } else if (is("OWNER") && row.optInt("accountId") == 0) {
                    int choice = JOptionPane.showOptionDialog(this,
                            "Nhân sự: " + row.optString("fullName") + " (" + row.optString("phone") + ")",
                            "Thao tác nhân sự", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                            new String[]{"Cấp tài khoản", "Đặt đơn giá ca", "Đóng"}, "Đóng");
                    if (choice == 0) {
                        showForm("ACCOUNT_CREATE_EMPLOYEE", "Cấp tài khoản", currentAction, data("employeeId", id),
                                new String[]{"email", "password", "specialtyId", "degree"},
                                new String[]{"Email", "Mật khẩu ban đầu", "Mã chuyên khoa (bác sĩ)", "Bằng cấp (bác sĩ)"});
                    } else if (choice == 1) {
                        showForm("EMPLOYEE_SET_RATE", "Đơn giá ca (VNĐ)", currentAction, data("id", id),
                                new String[]{"shiftRate"}, new String[]{"Đơn giá mỗi ca"});
                    }
                } else if (is("HR_MANAGER") && !isProtected(row.optString("employeeType"))) {
                    employeeForm(row);
                } else if (is("OWNER")) {
                    showForm("EMPLOYEE_SET_RATE", "Đơn giá ca (VNĐ)", currentAction, data("id", id),
                            new String[]{"shiftRate"}, new String[]{"Đơn giá mỗi ca"});
                } else {
                    UiTheme.showInfo(this, "SĐT: " + row.optString("phone") + " · " + label(row.optString("status")));
                }
                break;
            case "ASSET_LIST":
                if (!is("FACILITY", "NURSE", "OPS_MANAGER")) {
                    UiTheme.showInfo(this, "Số lượng: " + row.optInt("quantity") + "\nGhi chú: " + row.optString("note"));
                    return;
                }
                int pick = JOptionPane.showOptionDialog(this,
                        row.optString("name") + " (" + row.optString("room") + ") — SL: " + row.optInt("quantity")
                                + (row.has("affectedBookings") ? "\nLịch hẹn bị ảnh hưởng: " + row.optLong("affectedBookings") : ""),
                        "Thao tác tài sản / vật tư", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                        new String[]{"Cập nhật tình trạng", "Nhập/Xuất hoặc Đề xuất", "Đóng"}, "Đóng");
                if (pick == 0) selectAssetStatus(row);
                else if (pick == 1) stockActions(id);
                break;
            case "PROPOSAL_LIST":
                if (is("ACCOUNTANT") && "APPROVED".equals(row.optString("status")) && !row.has("expenseAt")) {
                    showForm("PROPOSAL_EXPENSE", "Hạn mức " + row.optLong("approvedLimit") + " ₫", currentAction,
                            data("id", id), new String[]{"amount", "document"}, new String[]{"Số tiền thực chi", "Mã chứng từ"});
                } else if (is("OWNER") && "PENDING".equals(row.optString("status"))) {
                    int dec = JOptionPane.showOptionDialog(this,
                            row.optString("name") + " (SL: " + row.optInt("quantity") + ")\nLý do: " + row.optString("reason"),
                            "Quyết định vật tư", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
                            new String[]{"Duyệt", "Không duyệt"}, "Duyệt");
                    if (dec == 0) reviewProposal(id, "APPROVED");
                    else if (dec == 1) reviewProposal(id, "REJECTED");
                } else {
                    UiTheme.showInfo(this, "Lý do: " + row.optString("reason") + "\nGhi chú duyệt: " + row.optString("reviewNote"));
                }
                break;
            case "CATALOG_LIST":
                catalogForm(row);
                break;
            case "ROOM_LIST":
                roomForm(row);
                break;
            case "CLINICAL_SERVICE_QUEUE":
                boolean prepared = row.optBoolean("prepared");
                String provider = row.optString("externalProvider");
                JSONObject order = data("appointmentId", row.optInt("appointmentId"), "orderId", id);
                if (!prepared && provider.isEmpty()) {
                    send("SERVICE_ORDER_PREPARE", order, r -> loadSection(currentAction));
                } else {
                    showForm("SERVICE_ORDER_COMPLETE", "Ghi kết quả dịch vụ", currentAction, order,
                            new String[]{"resultText"}, new String[]{"Kết quả thực hiện"});
                }
                break;
            case "PAYMENT_ADJUSTMENT_LIST":
                if (is("OWNER") && "PENDING".equals(row.optString("status"))) {
                    int dec = JOptionPane.showOptionDialog(this,
                            "Mã TT: " + row.optString("paymentCode") + "\nLý do: " + row.optString("reason"),
                            "Phê duyệt điều chỉnh", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                            new String[]{"Duyệt", "Từ chối", "Đóng"}, "Đóng");
                    if (dec == 0) adjustmentDecision(id, "APPROVED");
                    else if (dec == 1) adjustmentDecision(id, "REJECTED");
                } else if (is("ACCOUNTANT") && "APPROVED".equals(row.optString("status"))) {
                    showForm("PAYMENT_ADJUSTMENT_APPLY", "Ghi nhận đã hoàn", currentAction, data("id", id),
                            new String[]{"reference"}, new String[]{"Mã chứng từ hoàn tiền"});
                } else {
                    UiTheme.showInfo(this, "Lý do: " + row.optString("reason") + "\nChứng từ: " + row.optString("evidence"));
                }
                break;
            default:
                String current = row.optString("status");
                if ("DRAFT".equals(current) && is("OPS_MANAGER")) {
                    showForm("PAYROLL_TRANSITION", "Kiểm soát bảng lương", currentAction,
                            data("id", id, "status", "REVIEWED"), new String[]{"note"}, new String[]{"Nội dung xác nhận"});
                } else if ("REVIEWED".equals(current) && is("OWNER")) {
                    showForm("PAYROLL_TRANSITION", "Phê duyệt bảng lương", currentAction,
                            data("id", id, "status", "APPROVED"), new String[]{"note"}, new String[]{"Nội dung xác nhận"});
                } else if ("APPROVED".equals(current) && is("ACCOUNTANT")) {
                    showForm("PAYROLL_TRANSITION", "Ghi đã chi lương", currentAction,
                            data("id", id, "status", "PAID"), new String[]{"note"}, new String[]{"Nội dung xác nhận"});
                } else {
                    UiTheme.showInfo(this, DateTimeUtils.formatDate(row.optString("from")) + " – " + DateTimeUtils.formatDate(row.optString("to")) + "\nTổng: "
                            + row.optLong("total") + " ₫\nGhi chú: " + row.optString("lastNote"));
                }
        }
    }

    private void chooseEmployeeForPayroll() {
        send("EMPLOYEE_LIST", null, response -> {
            JSONArray data = response.optJSONArray("data");
            if (data == null) return;
            List<String> names = new ArrayList<>();
            List<Integer> ids = new ArrayList<>();
            for (int i = 0; i < data.length(); i++) {
                JSONObject entry = data.optJSONObject(i);
                if (entry == null || entry.optLong("shiftRate") <= 0) continue;
                ids.add(entry.optInt("id"));
                names.add(entry.optString("fullName") + " · #" + entry.optInt("id"));
            }
            if (ids.isEmpty()) {
                UiTheme.showInfo(this, "Chưa có nhân sự được thiết lập đơn giá ca.");
                return;
            }
            JComboBox<String> cbo = UiTheme.comboBox(names.toArray(new String[0]));
            if (JOptionPane.showConfirmDialog(this, cbo, "Chọn nhân sự", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            int empId = ids.get(cbo.getSelectedIndex());
            showForm("PAYROLL_PREPARE", "Lập bảng lương", "PAYROLL_LIST", data("employeeId", empId),
                    new String[]{"from", "to", "adjustment", "adjustmentReason", "evidence"},
                    new String[]{"Từ ngày dd/MM/yyyy", "Đến ngày dd/MM/yyyy", "Điều chỉnh VNĐ", "Lý do điều chỉnh", "Mã chứng từ"});
        });
    }

    private void chooseReport() {
        JTextField from = UiTheme.textField(12);
        JTextField to = UiTheme.textField(12);
        from.setText(DateTimeUtils.getTodayDisplay());
        to.setText(DateTimeUtils.getTodayDisplay());
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
        p.add(new JLabel("Từ ngày (dd/MM/yyyy):")); p.add(from);
        p.add(new JLabel("Đến ngày (dd/MM/yyyy):")); p.add(to);
        if (JOptionPane.showConfirmDialog(this, p, "Báo cáo vận hành theo kỳ",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        send("REPORT_SUMMARY", data("from", DateTimeUtils.toApiDate(from.getText()), "to", DateTimeUtils.toApiDate(to.getText())), this::showReport);
    }

    private void showReport(JSONObject response) {
        JSONObject summary = response.optJSONObject("data");
        if (summary == null) return;
        StringBuilder msg = new StringBuilder();
        msg.append("Tổng lịch: ").append(summary.optInt("appointments"))
                .append("\nĐã khám: ").append(summary.optInt("completed"))
                .append("\nBáo bận: ").append(summary.optInt("absences"))
                .append("\nLượt thay: ").append(summary.optInt("replacements"))
                .append("\nTài sản cần xử lý: ").append(summary.optInt("assetIssues"))
                .append("\nĐề xuất chờ duyệt: ").append(summary.optInt("pendingProposals"));
        if (summary.has("revenue")) msg.append("\nDoanh thu: ").append(DateTimeUtils.formatCurrency(summary.optLong("revenue")));

        StringBuilder csv = new StringBuilder("Ngày,Lịch hẹn,Đã khám,Đã hủy");
        boolean finance = summary.has("revenue");
        if (finance) csv.append(",Doanh thu VND");
        JSONArray days = summary.optJSONArray("daily");
        for (int i = 0; days != null && i < days.length(); i++) {
            JSONObject day = days.optJSONObject(i);
            csv.append('\n').append(DateTimeUtils.formatDate(day.optString("date"))).append(',').append(day.optInt("appointments"))
                    .append(',').append(day.optInt("completed")).append(',').append(day.optInt("cancelled"));
            if (finance) csv.append(',').append(day.optLong("revenue"));
        }

        int choice = JOptionPane.showOptionDialog(this, msg.toString(), "Báo cáo vận hành",
                JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                new String[]{"Xuất CSV", "Đóng"}, "Đóng");
        if (choice == 0) {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("bao-cao-van-hanh.csv"));
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                try {
                    Files.write(chooser.getSelectedFile().toPath(), csv.toString().getBytes(StandardCharsets.UTF_8));
                    UiTheme.showInfo(this, "Đã xuất CSV tới:\n" + chooser.getSelectedFile().getAbsolutePath());
                } catch (Exception ex) {
                    UiTheme.showError(this, "Không thể lưu tệp CSV: " + ex.getMessage());
                }
            }
        }
    }

    private void catalogForm(JSONObject row) {
        showForm("CATALOG_SERVICE_SAVE", "Cấu hình dịch vụ", "CATALOG_LIST", row,
                new String[]{"code", "name", "type", "specialtyId", "bodyRegion", "fee", "inHouse", "active"},
                new String[]{"Mã", "Tên", "CONSULTATION / DIAGNOSTIC / PROCEDURE", "Mã chuyên khoa (0 nếu dùng chung)",
                        "Vùng cơ thể", "Giá VNĐ", "Thực hiện nội bộ (1/0)", "Hoạt động (1/0)"});
    }

    private void roomForm(JSONObject row) {
        showForm("ROOM_SAVE", "Cấu hình phòng", "ROOM_LIST", row,
                new String[]{"code", "name", "type", "status", "capacity"},
                new String[]{"Mã phòng", "Tên", "CLINIC / PROCEDURE / SUPPORT", "ACTIVE / MAINTENANCE / INACTIVE", "Sức chứa"});
    }

    private void employeeForm(JSONObject row) {
        int id = row.optInt("id");
        String[] types = {"DOCTOR", "NURSE", "STAFF", "FACILITY", "ACCOUNTANT", "HR_MANAGER", "OPS_MANAGER", "ADMIN"};
        String selectedType = row.optString("employeeType");
        if (id == 0 || row.optInt("accountId") == 0) {
            String[] labels = new String[types.length];
            for (int i = 0; i < types.length; i++) labels[i] = label(types[i]);
            JComboBox<String> cbo = UiTheme.comboBox(labels);
            if (JOptionPane.showConfirmDialog(this, cbo, "Chọn loại nhân sự",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            selectedType = types[cbo.getSelectedIndex()];
        }
        JSONObject fields = data("id", id, "employeeType", selectedType,
                "status", id == 0 ? "PENDING" : row.optString("status"),
                "fullName", row.optString("fullName"), "phone", row.optString("phone"));
        showForm("EMPLOYEE_SAVE", id == 0 ? "Nhập thông tin nhân sự mới" : "Cập nhật hồ sơ nhân sự", "EMPLOYEE_LIST", fields,
                new String[]{"fullName", "phone"}, new String[]{"Họ tên", "Số điện thoại"});
    }

    private void stockActions(int id) {
        Runnable count = () -> showForm("ASSET_COUNT", "Nhập hoặc xuất vật tư", "ASSET_LIST", data("id", id),
                new String[]{"delta", "document", "note"}, new String[]{"Số lượng (+ nhập / - xuất)", "Chứng từ", "Lý do"});
        if (is("OPS_MANAGER")) {
            count.run();
        } else if (is("NURSE")) {
            selectProposalUrgency(id);
        } else {
            int pick = JOptionPane.showOptionDialog(this, "Chọn thao tác vật tư:", "Vật tư",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                    new String[]{"Nhập / Xuất", "Đề xuất vật tư", "Đóng"}, "Đóng");
            if (pick == 0) count.run();
            else if (pick == 1) selectProposalUrgency(id);
        }
    }

    private void selectAssetStatus(JSONObject asset) {
        String[] codes = {"AVAILABLE", "BROKEN", "LOW_STOCK", "OUT_OF_STOCK", "MAINTENANCE"};
        String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) labels[i] = label(codes[i]);
        JComboBox<String> cbo = UiTheme.comboBox(labels);
        if (JOptionPane.showConfirmDialog(this, cbo, "Tình trạng tài sản",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        int index = cbo.getSelectedIndex();
        if (is("FACILITY", "OPS_MANAGER")) {
            showForm("ASSET_SET_STATUS", labels[index], "ASSET_LIST",
                    data("id", asset.optInt("id"), "status", codes[index],
                            "maintenanceDueDate", asset.optString("maintenanceDueDate")),
                    new String[]{"note", "maintenanceDueDate"},
                    new String[]{"Ghi chú", "Hạn kiểm tra bảo trì (dd/MM/yyyy)"});
        } else {
            showForm("ASSET_SET_STATUS", labels[index], "ASSET_LIST",
                    data("id", asset.optInt("id"), "status", codes[index]),
                    new String[]{"note"}, new String[]{"Ghi chú"});
        }
    }

    private void selectProposalUrgency(int id) {
        JComboBox<String> cbo = UiTheme.comboBox(new String[]{"Bình thường", "Khẩn"});
        if (JOptionPane.showConfirmDialog(this, cbo, "Mức khẩn của đề xuất",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        showForm("PROPOSAL_CREATE", "Đề xuất vật tư", "PROPOSAL_LIST",
                data("assetId", id, "urgency", cbo.getSelectedIndex() == 0 ? "NORMAL" : "URGENT"),
                new String[]{"quantity", "reason"}, new String[]{"Số lượng", "Lý do"});
    }

    private void reviewProposal(int id, String decision) {
        send("PROPOSAL_REVIEW", data("id", id, "decision", decision), r -> loadSection("PROPOSAL_LIST"));
    }

    private void employeeDecision(int id, boolean approved) {
        send("EMPLOYEE_REVIEW", data("id", id, "approved", approved), r -> loadSection("EMPLOYEE_LIST"));
    }

    private void adjustmentDecision(int id, String decision) {
        showForm("PAYMENT_ADJUSTMENT_REVIEW", "Phê duyệt điều chỉnh", "PAYMENT_ADJUSTMENT_LIST",
                data("id", id, "decision", decision), new String[]{"note"}, new String[]{"Lý do quyết định"});
    }

    private void showForm(String action, String title, String section, JSONObject data, String[] keys, String[] labels) {
        JPanel p = new JPanel(new GridLayout(keys.length, 2, 8, 8));
        JTextField[] fields = new JTextField[keys.length];
        for (int i = 0; i < keys.length; i++) {
            p.add(new JLabel(labels[i] + ":"));
            fields[i] = "password".equals(keys[i]) ? UiTheme.passwordField(18) : UiTheme.textField(18);
            String value = data.optString(keys[i]);
            if ("from".equals(keys[i]) || "to".equals(keys[i]) || "maintenanceDueDate".equals(keys[i])) {
                value = value.isBlank() ? DateTimeUtils.getTodayDisplay() : DateTimeUtils.formatDate(value);
            }
            fields[i].setText(value);
            p.add(fields[i]);
        }
        if (JOptionPane.showConfirmDialog(this, p, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                != JOptionPane.OK_OPTION) return;
        for (int i = 0; i < keys.length; i++) {
            if (fields[i] instanceof JPasswordField) {
                data.put(keys[i], new String(((JPasswordField) fields[i]).getPassword()));
            } else {
                String value = fields[i].getText().trim();
                if ("from".equals(keys[i]) || "to".equals(keys[i]) || "maintenanceDueDate".equals(keys[i])) {
                    value = DateTimeUtils.toApiDate(value);
                }
                data.put(keys[i], value);
            }
        }
        send(action, data, r -> loadSection(section));
    }

    private void send(String action, JSONObject data, java.util.function.Consumer<JSONObject> onSuccess) {
        TcpClient.sendRequest(action, data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { onSuccess.accept(response); }
            @Override public void onError(String message) { UiTheme.showError(ClinicOperationsPanel.this, message); }
        });
    }

    private boolean is(String... roles) {
        for (String accepted : roles) if (accepted.equals(role)) return true;
        return false;
    }

    private boolean isProtected(String type) {
        return "OWNER".equals(type) || "ADMIN".equals(type) || "HR_MANAGER".equals(type) || "OPS_MANAGER".equals(type);
    }

    private static JSONObject data(Object... fields) {
        JSONObject result = new JSONObject();
        for (int i = 0; i < fields.length; i += 2) result.put((String) fields[i], fields[i + 1]);
        return result;
    }

    private static String label(String value) {
        switch (value) {
            case "OWNER": return "Chủ phòng khám";
            case "ADMIN": return "Admin";
            case "DOCTOR": return "Bác sĩ";
            case "NURSE": return "Phụ tá";
            case "STAFF": return "Lễ tân";
            case "FACILITY": return "Kỹ thuật";
            case "ACCOUNTANT": return "Kế toán";
            case "HR_MANAGER": return "Quản lý nhân sự";
            case "OPS_MANAGER": return "Quản lý vận hành";
            case "ACTIVE": return "Đang làm";
            case "INACTIVE": return "Ngừng hoạt động";
            case "AVAILABLE": return "Hoạt động";
            case "BROKEN": return "Hỏng";
            case "LOW_STOCK": return "Sắp hết";
            case "OUT_OF_STOCK": return "Đã hết";
            case "MAINTENANCE": return "Bảo trì";
            case "DRAFT": return "Chờ kiểm soát";
            case "REVIEWED": return "Đã kiểm soát";
            case "APPROVED": return "Đã duyệt";
            case "REJECTED": return "Đã từ chối";
            case "PAID": return "Đã chi";
            case "PENDING": return "Chờ duyệt";
            case "APPLIED": return "Đã hoàn";
            case "URGENT": return "Khẩn";
            case "NORMAL": return "Bình thường";
            default: return value;
        }
    }
}
