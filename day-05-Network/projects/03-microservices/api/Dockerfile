FROM python:3.12-alpine
WORKDIR /app
RUN pip install --no-cache-dir flask pymysql redis requests
COPY app.py .
EXPOSE 5000
CMD ["python", "app.py"]
