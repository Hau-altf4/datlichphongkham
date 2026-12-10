package com.phongkham.server;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Giao diện Desktop Standalone (Java Swing) quản trị TCP Socket Server:
 * Tab 1: Giám sát IP, Socket, gói tin Chuỗi & File.
 * Tab 2: Quản lý IP kết nối & Lock/Unlock IP.
 * Tab 3: Log quản lý lỗi & xuất file log.
 */
final class ClinicServerFrame extends JFrame implements ClinicServerMonitor.MonitorListener {
    private final int port;
    private final boolean tls;
    private final AtomicBoolean refreshQueued = new AtomicBoolean(false);

    private JLabel lblStatus;
    private JLabel lblNetworkInfo;
    private JLabel lblStats;
    private JComboBox<String> cboBindHost;
    private JButton btnToggleServer;

    // Tab 1: Giám sát TCP & File
    private JTextArea txtPacketLog;
    private JCheckBox chkAutoScroll;
    private DefaultListModel<String> fileListModel;

    // Tab 2: Quản lý IP & Lock
    private DefaultTableModel ipTableModel;
    private JTable tblIps;
    private JTextField txtTargetIp;
    private JTextField txtLockReason;
    private JCheckBox chkAutoLock;

    // Tab 3: Log quản lý lỗi
    private DefaultTableModel errorTableModel;
    private JTable tblErrors;
    private JComboBox<String> cboErrorFilter;
    private JTextField txtErrorSearch;
    private JTextArea txtErrorDetail;

    ClinicServerFrame(String defaultBindHost, int port, boolean tls) {
        super("Phòng Khám Lê Lợi — TCP Socket Server Standalone");
        this.port = port;
        this.tls = tls;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1040, 720);
        setMinimumSize(new Dimension(920, 620));
        setLocationRelativeTo(null);

        buildUi(defaultBindHost);
        ClinicServerMonitor.addListener(this);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                ClinicServerMonitor.removeListener(ClinicServerFrame.this);
                ServerMain.stopServer();
                System.exit(0);
            }
        });

        refreshView();
    }

    private void buildUi(String defaultBindHost) {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(10, 12, 10, 12));
        root.setBackground(new Color(241, 245, 249));
        setContentViewOrRoot(root);

        // Header panel
        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setBackground(new Color(15, 23, 42));
        header.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel topRow = new JPanel(new BorderLayout(10, 4));
        topRow.setOpaque(false);

        JLabel title = new JLabel("MÁY CHỦ TCP SOCKET STANDALONE — PHÒNG KHÁM LÊ LỢI");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 16));

        lblStatus = new JLabel("● ĐANG KHỞI TẠO");
        lblStatus.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblStatus.setForeground(new Color(250, 204, 21));

        topRow.add(title, BorderLayout.WEST);
        topRow.add(lblStatus, BorderLayout.EAST);

        JPanel midRow = new JPanel(new BorderLayout(10, 4));
        midRow.setOpaque(false);

        lblNetworkInfo = new JLabel();
        lblNetworkInfo.setForeground(new Color(203, 213, 225));
        lblNetworkInfo.setFont(new Font("SansSerif", Font.PLAIN, 12));

        JPanel controlBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controlBox.setOpaque(false);
        JLabel lblBind = new JLabel("Bind IP:");
        lblBind.setForeground(Color.WHITE);
        cboBindHost = new JComboBox<>(new String[]{"127.0.0.1", "0.0.0.0"});
        if ("0.0.0.0".equals(defaultBindHost)) {
            cboBindHost.setSelectedItem("0.0.0.0");
        } else if (!"127.0.0.1".equals(defaultBindHost)) {
            cboBindHost.addItem(defaultBindHost);
            cboBindHost.setSelectedItem(defaultBindHost);
        }
        btnToggleServer = new JButton("Dừng Server");
        btnToggleServer.setFocusPainted(false);
        btnToggleServer.addActionListener(e -> toggleServer());

        controlBox.add(lblBind);
        controlBox.add(cboBindHost);
        controlBox.add(btnToggleServer);

        midRow.add(lblNetworkInfo, BorderLayout.CENTER);
        midRow.add(controlBox, BorderLayout.EAST);

        lblStats = new JLabel();
        lblStats.setForeground(new Color(125, 211, 252));
        lblStats.setFont(new Font("SansSerif", Font.BOLD, 12));

        header.add(topRow, BorderLayout.NORTH);
        header.add(midRow, BorderLayout.CENTER);
        header.add(lblStats, BorderLayout.SOUTH);

        root.add(header, BorderLayout.NORTH);

        // 3 Tabs
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.addTab("1. Giám sát TCP & Gói tin", buildMonitorTab());
        tabs.addTab("2. Quản lý IP kết nối & Lock", buildIpManagerTab());
        tabs.addTab("3. Log quản lý lỗi", buildErrorLogTab());

        root.add(tabs, BorderLayout.CENTER);
    }

    private void setContentViewOrRoot(JPanel root) {
        setContentPane(root);
    }

    private JPanel buildMonitorTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel toolbar = new JPanel(new BorderLayout());
        JLabel hint = new JLabel("Nhật ký giao tiếp thuần TCP Socket (Chuỗi JSON UTF-8 & truyền File nhị phân — không HTTP/HTTPS/API/Microservice):");
        hint.setFont(new Font("SansSerif", Font.PLAIN, 12));

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        chkAutoScroll = new JCheckBox("Tự cuộn xuống cuối", true);
        JButton btnClear = new JButton("Xóa log gói tin");
        btnClear.addActionListener(e -> ClinicServerMonitor.clearPacketLogs());
        rightActions.add(chkAutoScroll);
        rightActions.add(btnClear);

        toolbar.add(hint, BorderLayout.WEST);
        toolbar.add(rightActions, BorderLayout.EAST);

        txtPacketLog = new JTextArea();
        txtPacketLog.setEditable(false);
        txtPacketLog.setBackground(new Color(17, 24, 39));
        txtPacketLog.setForeground(new Color(226, 232, 240));
        txtPacketLog.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(txtPacketLog);

        // Bottom: Server files folder
        JPanel filePanel = new JPanel(new BorderLayout(6, 4));
        filePanel.setBorder(BorderFactory.createTitledBorder("Thư mục File TCP trên Server (" + ClinicServerMonitor.serverFilesDirectory() + ")"));
        filePanel.setPreferredSize(new Dimension(0, 130));

        fileListModel = new DefaultListModel<>();
        JList<String> fileList = new JList<>(fileListModel);
        fileList.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JButton btnRefreshFiles = new JButton("Làm mới DS File");
        btnRefreshFiles.addActionListener(e -> refreshServerFiles());

        filePanel.add(new JScrollPane(fileList), BorderLayout.CENTER);
        filePanel.add(btnRefreshFiles, BorderLayout.EAST);

        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(logScroll, BorderLayout.CENTER);
        panel.add(filePanel, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildIpManagerTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));

        String[] cols = {
                "IP Client", "Port cuối", "Tài khoản / Vai trò", "Kết nối mở",
                "Gói Chuỗi", "Gói File", "Số lỗi", "Hoạt động cuối", "Trạng thái", "Lý do khóa"
        };
        ipTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tblIps = new JTable(ipTableModel);
        tblIps.setRowHeight(26);
        tblIps.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblIps.getColumnModel().getColumn(8).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                String text = String.valueOf(value);
                if (!isSelected) {
                    if (text.contains("LOCK")) {
                        c.setForeground(new Color(185, 28, 28));
                        c.setBackground(new Color(254, 226, 226));
                    } else {
                        c.setForeground(new Color(21, 128, 61));
                        c.setBackground(Color.WHITE);
                    }
                }
                return c;
            }
        });
        tblIps.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tblIps.getSelectedRow() >= 0) {
                txtTargetIp.setText(String.valueOf(ipTableModel.getValueAt(tblIps.getSelectedRow(), 0)));
            }
        });

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        controls.setBorder(BorderFactory.createTitledBorder("Thao tác Khóa / Mở khóa IP (Lock IP)"));
        txtTargetIp = new JTextField(14);
        txtLockReason = new JTextField(18);
        txtLockReason.setText("Vi phạm / Spam gói tin");

        JButton btnLock = new JButton("Khóa IP (Lock)");
        btnLock.setBackground(new Color(220, 38, 38));
        btnLock.setForeground(Color.WHITE);
        btnLock.addActionListener(e -> {
            String ip = txtTargetIp.getText().trim();
            if (ip.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn dòng hoặc nhập IP cần khóa.");
                return;
            }
            ClinicServerMonitor.lockIp(ip, txtLockReason.getText());
        });

        JButton btnUnlock = new JButton("Mở khóa IP");
        btnUnlock.setBackground(new Color(22, 163, 74));
        btnUnlock.setForeground(Color.WHITE);
        btnUnlock.addActionListener(e -> {
            String ip = txtTargetIp.getText().trim();
            if (ip.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn dòng hoặc nhập IP cần mở khóa.");
                return;
            }
            ClinicServerMonitor.unlockIp(ip);
        });

        chkAutoLock = new JCheckBox("Tự động Lock IP khi >= 10 lỗi", ClinicServerMonitor.isAutoLockEnabled());
        chkAutoLock.addActionListener(e -> ClinicServerMonitor.setAutoLockEnabled(chkAutoLock.isSelected()));

        controls.add(new JLabel("IP:"));
        controls.add(txtTargetIp);
        controls.add(new JLabel("Lý do:"));
        controls.add(txtLockReason);
        controls.add(btnLock);
        controls.add(btnUnlock);
        controls.add(chkAutoLock);

        panel.add(new JScrollPane(tblIps), BorderLayout.CENTER);
        panel.add(controls, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildErrorLogTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cboErrorFilter = new JComboBox<>(new String[]{
                "Tất cả", "IP_BLOCKED", "VALIDATION_ERROR", "UNAUTHENTICATED",
                "FORBIDDEN", "CONFLICT", "RATE_LIMIT", "REQUEST_TOO_LARGE",
                "IO_ERROR", "FILE_ERROR", "INTERNAL_ERROR"
        });
        cboErrorFilter.addActionListener(e -> refreshErrors());

        txtErrorSearch = new JTextField(16);
        txtErrorSearch.addActionListener(e -> refreshErrors());
        JButton btnSearch = new JButton("Lọc");
        btnSearch.addActionListener(e -> refreshErrors());

        JButton btnExport = new JButton("Xuất Log lỗi (.txt)");
        btnExport.addActionListener(e -> exportErrors());

        JButton btnClearErrors = new JButton("Xóa Log lỗi");
        btnClearErrors.addActionListener(e -> ClinicServerMonitor.clearErrorLogs());

        filterBar.add(new JLabel("Mã lỗi:"));
        filterBar.add(cboErrorFilter);
        filterBar.add(new JLabel("Tìm IP/từ khóa:"));
        filterBar.add(txtErrorSearch);
        filterBar.add(btnSearch);
        filterBar.add(btnExport);
        filterBar.add(btnClearErrors);

        String[] cols = {"Thời gian", "IP Client", "Mã lỗi", "Action", "Request ID", "Chi tiết lỗi"};
        errorTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tblErrors = new JTable(errorTableModel);
        tblErrors.setRowHeight(24);
        tblErrors.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tblErrors.getSelectedRow() >= 0) {
                int r = tblErrors.getSelectedRow();
                txtErrorDetail.setText(String.format(
                        "Thời gian: %s%nIP Client: %s%nMã lỗi: %s%nAction: %s%nRequest ID: %s%nNội dung: %s",
                        errorTableModel.getValueAt(r, 0),
                        errorTableModel.getValueAt(r, 1),
                        errorTableModel.getValueAt(r, 2),
                        errorTableModel.getValueAt(r, 3),
                        errorTableModel.getValueAt(r, 4),
                        errorTableModel.getValueAt(r, 5)
                ));
            }
        });

        txtErrorDetail = new JTextArea(5, 40);
        txtErrorDetail.setEditable(false);
        txtErrorDetail.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane detailScroll = new JScrollPane(txtErrorDetail);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Chi tiết lỗi đang chọn"));

        panel.add(filterBar, BorderLayout.NORTH);
        panel.add(new JScrollPane(tblErrors), BorderLayout.CENTER);
        panel.add(detailScroll, BorderLayout.SOUTH);
        return panel;
    }

    private void toggleServer() {
        if (ServerMain.isServerRunning()) {
            ServerMain.stopServer();
        } else {
            String host = String.valueOf(cboBindHost.getSelectedItem());
            ServerMain.startServerAsync(host, port, tls);
        }
        refreshView();
    }

    private void exportErrors() {
        Path out = ClinicServerMonitor.serverFilesDirectory().resolve("server-error-log.txt");
        try {
            String saved = ClinicServerMonitor.exportErrorsToFile(out);
            refreshServerFiles();
            JOptionPane.showMessageDialog(this, "Đã xuất log lỗi ra file:\n" + saved);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Không thể xuất file log: " + ex.getMessage(),
                    "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override
    public void onMonitorChanged() {
        if (refreshQueued.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                refreshQueued.set(false);
                refreshView();
            });
        }
    }

    private void refreshView() {
        boolean running = ServerMain.isServerRunning();
        String bindHost = ServerMain.currentBindHost();
        if (running) {
            lblStatus.setText("● ĐANG CHẠY (" + bindHost + ":" + port + ")");
            lblStatus.setForeground(new Color(74, 222, 128));
            btnToggleServer.setText("Dừng Server");
            cboBindHost.setEnabled(false);
        } else {
            lblStatus.setText("● ĐÃ DỪNG");
            lblStatus.setForeground(new Color(248, 113, 113));
            btnToggleServer.setText("Bật Server");
            cboBindHost.setEnabled(true);
        }
        lblNetworkInfo.setText("IP LAN: " + ClinicServerMonitor.detectLanIps()
                + "   |   Socket Bind: " + bindHost + ":" + port
                + "   |   Emulator: 10.0.2.2:" + port
                + (tls ? "   |   TLS: BẬT" : "   |   TCP Socket Thuần"));
        lblStats.setText(String.format(
                "Kết nối đang mở: %d   |   Tổng kết nối: %d   |   Gói Chuỗi: %d   |   Gói File: %d   |   IP đang Lock: %d   |   Tổng lỗi: %d",
                ClinicServerMonitor.activeConnections(),
                ClinicServerMonitor.totalConnections(),
                ClinicServerMonitor.stringPackets(),
                ClinicServerMonitor.filePackets(),
                ClinicServerMonitor.lockedIpCount(),
                ClinicServerMonitor.totalErrors()
        ));

        StringBuilder logBuilder = new StringBuilder();
        for (String line : ClinicServerMonitor.snapshotPackets()) {
            logBuilder.append(line).append('\n');
        }
        txtPacketLog.setText(logBuilder.toString());
        if (chkAutoScroll.isSelected()) {
            txtPacketLog.setCaretPosition(txtPacketLog.getDocument().getLength());
        }

        refreshIps();
        refreshErrors();
        refreshServerFiles();
    }

    private void refreshIps() {
        String selectedIp = null;
        int row = tblIps.getSelectedRow();
        if (row >= 0 && row < ipTableModel.getRowCount()) {
            selectedIp = String.valueOf(ipTableModel.getValueAt(row, 0));
        }
        ipTableModel.setRowCount(0);
        int restoreRow = -1;
        List<ClinicServerMonitor.ClientIpRecord> clients = ClinicServerMonitor.snapshotClients();
        for (int i = 0; i < clients.size(); i++) {
            ClinicServerMonitor.ClientIpRecord c = clients.get(i);
            ipTableModel.addRow(new Object[]{
                    c.ip,
                    c.lastPort,
                    c.lastUser,
                    c.activeConnections.get(),
                    c.stringPackets.get(),
                    c.filePackets.get(),
                    c.errorCount.get(),
                    c.lastSeen,
                    c.locked ? "ĐÃ LOCK" : "HOẠT ĐỘNG",
                    c.lockReason
            });
            if (c.ip.equals(selectedIp)) restoreRow = i;
        }
        if (restoreRow >= 0) {
            tblIps.setRowSelectionInterval(restoreRow, restoreRow);
        }
    }

    private void refreshErrors() {
        String codeFilter = String.valueOf(cboErrorFilter.getSelectedItem());
        String keyword = txtErrorSearch.getText().trim().toLowerCase(Locale.ROOT);
        errorTableModel.setRowCount(0);
        for (ClinicServerMonitor.ErrorEntry e : ClinicServerMonitor.snapshotErrors()) {
            if (!"Tất cả".equals(codeFilter) && !codeFilter.equals(e.errorCode)) continue;
            if (!keyword.isEmpty()) {
                String hay = (e.ip + " " + e.errorCode + " " + e.action + " " + e.message).toLowerCase(Locale.ROOT);
                if (!hay.contains(keyword)) continue;
            }
            errorTableModel.addRow(new Object[]{e.time, e.ip, e.errorCode, e.action, e.requestId, e.message});
        }
    }

    private void refreshServerFiles() {
        fileListModel.clear();
        Path dir = ClinicServerMonitor.serverFilesDirectory();
        try (var stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).sorted().forEach(path -> {
                try {
                    fileListModel.addElement(path.getFileName() + "  (" + Files.size(path) + " bytes)");
                } catch (IOException ignored) {}
            });
        } catch (IOException ignored) {}
    }
}
