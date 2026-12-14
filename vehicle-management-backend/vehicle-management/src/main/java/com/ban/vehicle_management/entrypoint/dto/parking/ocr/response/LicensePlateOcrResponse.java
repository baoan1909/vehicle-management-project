package com.ban.vehicle_management.entrypoint.dto.parking.ocr.response;

import java.util.List;

public record LicensePlateOcrResponse(
        String requestId,
        String licensePlate,
        String normalizedLicensePlate,
        String formattedLicensePlate,
        String plateType,
        Boolean validFormat,
        Integer correctionCount,
        LicensePlateOcrBoundingBoxResponse bbox,
        Double confidence,
        Double detectorConfidence,
        Double ocrConfidence,
        boolean needsReview,
        Double processingMs,
        String modelVersion,
        String modelStage,
        List<String> reviewReasons,
        List<LicensePlateOcrDetectionResponse> detections,
        List<LicensePlateOcrCandidateResponse> candidates
) {


    public record LicensePlateOcrCandidateResponse(
            String licensePlate,
            String normalizedLicensePlate,
            String formattedLicensePlate,
            String plateType,
            Boolean validFormat,
            Integer correctionCount,
            LicensePlateOcrBoundingBoxResponse bbox,
            Double confidence,
            Double detectorConfidence,
            Double ocrConfidence
    ) {

    }

    public record LicensePlateOcrDetectionResponse(
            LicensePlateOcrBoundingBoxResponse bbox,
            Double confidence,
            Integer classId
    ) {

    }

    public record LicensePlateOcrBoundingBoxResponse(
            Integer x1,
            Integer y1,
            Integer x2,
            Integer y2
    ) {

    }
}
