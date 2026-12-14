package com.phongkham.desktop.ui.panels;

import com.phongkham.desktop.models.NotificationItem;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

public class NotificationsPanel extends JPanel implements Refreshable {
    private final List<NotificationItem> allItems = new ArrayList<>();
    private final List<NotificationItem> filteredItems = new ArrayList<>();
    private final JComboBox<String> cboFilter = UiTheme.comboBox(new String[]{"Tất cả", "Chưa đọc", "Đã đọc"});
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Trạng thái", "Loại", "Tiêu đề", "Nội dung", "Thời gian"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public NotificationsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel actions = UiTheme.wrapBar();
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnReadOne = UiTheme.primaryButton("Xem & Đánh dấu đã đọc");
        JButton btnReadAll = UiTheme.successButton("Đánh dấu tất cả đã đọc");
        actions.add(new JLabel("Lọc:"));
        actions.add(cboFilter);
        actions.add(btnRefresh);
        actions.add(btnReadOne);
        actions.add(btnReadAll);
        JPanel top = UiTheme.pageHeader("Thông báo hệ thống", actions);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(55);
        table.getColumnModel().getColumn(1).setMaxWidth(95);
        table.getColumnModel().getColumn(2).setMaxWidth(110);

        add(top, BorderLayout.NORTH);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        cboFilter.addActionListener(e -> applyFilter());
        btnRefresh.addActionListener(e -> refreshData());
        btnReadOne.addActionListener(e -> openSelected());
        btnReadAll.addActionListener(e -> markRead(0));
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("NOTIFICATION_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                allItems.clear();
                allItems.addAll(ClinicSocketService.readNotifications(response.optJSONArray("data")));
                applyFilter();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(NotificationsPanel.this, message);
            }
        });
    }

    private void applyFilter() {
        int idx = cboFilter.getSelectedIndex();
        filteredItems.clear();
        model.setRowCount(0);
        for (NotificationItem item : allItems) {
            if (idx == 1 && item.isRead()) continue;
            if (idx == 2 && !item.isRead()) continue;
            filteredItems.add(item);
            model.addRow(new Object[]{
                    item.getId(),
                    item.isRead() ? "Đã đọc" : "Chưa đọc",
                    item.getType(),
                    item.getTitle(),
                    item.getContent(),
                    item.getCreatedAt()
            });
        }
    }

    private void openSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= filteredItems.size()) {
            UiTheme.showError(this, "Vui lòng chọn một thông báo.");
            return;
        }
        NotificationItem item = filteredItems.get(row);
        if (!item.isRead()) {
            markRead(item.getId());
        }
        UiTheme.showInfo(this, item.getTitle() + "\n\n" + item.getContent() + "\n\nThời gian: " + item.getCreatedAt());
    }

    private void markRead(int id) {
        JSONObject data = new JSONObject();
        data.put("notificationId", id);
        TcpClient.sendRequest("NOTIFICATION_MARK_READ", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                refreshData();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(NotificationsPanel.this, message);
            }
        });
    }
}
