package com.ban.vehicle_management.application.system.dataexport.model;

public record ExportFile(String filename, String contentType, byte[] bytes, int rowCount) {
}
