package com.phongkham.desktop.models;

import java.io.Serializable;

public class ShiftAssignment implements Serializable {
    private int id;
    private String maCa;
    private int maBacSi;
    private String tenBacSi;
    private int maYTa;
    private String tenYTa;
    private String maPhong;
    private String tenPhong;
    private String ngayLam;
    private String gioBatDau;
    private String gioKetThuc;
    private String trangThai;

    public ShiftAssignment() {
        this.trangThai = "Đã lên lịch";
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getMaCa() { return maCa; }
    public void setMaCa(String maCa) { this.maCa = maCa; }

    public int getMaBacSi() { return maBacSi; }
    public void setMaBacSi(int maBacSi) { this.maBacSi = maBacSi; }

    public String getTenBacSi() { return tenBacSi; }
    public void setTenBacSi(String tenBacSi) { this.tenBacSi = tenBacSi; }

    public int getMaYTa() { return maYTa; }
    public void setMaYTa(int maYTa) { this.maYTa = maYTa; }

    public String getTenYTa() { return tenYTa; }
    public void setTenYTa(String tenYTa) { this.tenYTa = tenYTa; }

    public String getMaPhong() { return maPhong; }
    public void setMaPhong(String maPhong) { this.maPhong = maPhong; }

    public String getTenPhong() { return tenPhong; }
    public void setTenPhong(String tenPhong) { this.tenPhong = tenPhong; }

    public String getNgayLam() { return ngayLam; }
    public void setNgayLam(String ngayLam) { this.ngayLam = ngayLam; }

    public String getGioBatDau() { return gioBatDau; }
    public void setGioBatDau(String gioBatDau) { this.gioBatDau = gioBatDau; }

    public String getGioKetThuc() { return gioKetThuc; }
    public void setGioKetThuc(String gioKetThuc) { this.gioKetThuc = gioKetThuc; }

    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
}
