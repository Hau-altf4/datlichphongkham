package com.phongkham.desktop.models;

import java.io.Serializable;

public class ClinicRoom implements Serializable {
    private String maPhong;
    private String tenPhong;
    private String loaiPhong;
    private String trangThai;

    public ClinicRoom() {
        this.trangThai = "ACTIVE";
    }

    public String getMaPhong() { return maPhong; }
    public void setMaPhong(String maPhong) { this.maPhong = maPhong; }

    public String getTenPhong() { return tenPhong; }
    public void setTenPhong(String tenPhong) { this.tenPhong = tenPhong; }

    public String getLoaiPhong() { return loaiPhong; }
    public void setLoaiPhong(String loaiPhong) { this.loaiPhong = loaiPhong; }

    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
}
