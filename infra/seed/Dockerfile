FROM python:3.12-alpine
WORKDIR /seed
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY gerar_pacientes.py .
CMD ["python", "gerar_pacientes.py"]
