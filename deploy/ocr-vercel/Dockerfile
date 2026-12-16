FROM ghcr.io/baoan1909/license-plate-recognition-yolov7-and-cnn-model:v5-candidate

ENV OCR_HOST=0.0.0.0 \
    OCR_PORT=8010 \
    OCR_FORCE_CPU=true \
    OMP_NUM_THREADS=1 \
    OPENBLAS_NUM_THREADS=1 \
    MKL_NUM_THREADS=1 \
    NUMEXPR_NUM_THREADS=1 \
    HOME=/tmp \
    XDG_CACHE_HOME=/tmp/.cache \
    MPLCONFIGDIR=/tmp/matplotlib

USER 10001:10001

EXPOSE 8010

CMD ["python", "-m", "uvicorn", "ocr_service.main:app", "--host", "0.0.0.0", "--port", "8010", "--workers", "1"]