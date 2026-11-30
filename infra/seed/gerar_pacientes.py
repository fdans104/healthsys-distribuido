"""
Massa de dados do HealthSys: gera pacientes fictícios com CPF válido e insere com COPY.

    docker compose run --rm --build seed-pacientes                # 10.000 pacientes
    docker compose run --rm -e QUANTIDADE=1000 seed-pacientes

Os dados são sempre os mesmos (semente fixa) e rodar de novo não duplica ninguém (CPF é único).
Os pacientes entram direto no banco: não geram eventos no Kafka nem avisos.

LGPD: o CPF é gravado cifrado (AES-256-GCM) e com um índice de busca (HMAC-SHA256), exatamente como o
patient-service faz (CifraDeCpf.java). Por isso este script precisa do mesmo CPF_SEGREDO do serviço.
Para apagá-los depois: DELETE FROM pacientes WHERE email LIKE '%@carga.exemplo';
"""
import base64
import hashlib
import hmac
import os
import random
import unicodedata
from datetime import date, datetime, timedelta

import psycopg
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

NOMES = ["Ana", "Antônio", "Beatriz", "Bruno", "Camila", "Carlos", "Daniela", "Diego", "Eduarda", "Eduardo",
         "Fernanda", "Felipe", "Gabriela", "Gustavo", "Helena", "Heitor", "Isabela", "Igor", "Júlia", "João",
         "Larissa", "Lucas", "Mariana", "Mateus", "Natália", "Nicolas", "Olívia", "Otávio", "Patrícia", "Pedro",
         "Rafaela", "Rafael", "Sabrina", "Samuel", "Tatiane", "Thiago", "Valéria", "Vinícius", "Yasmin", "Caio"]
SOBRENOMES = ["Almeida", "Alves", "Araújo", "Barbosa", "Barros", "Cardoso", "Carvalho", "Castro", "Cavalcante",
              "Costa", "Dias", "Farias", "Ferreira", "Freitas", "Gomes", "Lima", "Lopes", "Machado", "Martins",
              "Melo", "Mendes", "Moreira", "Nascimento", "Nogueira", "Oliveira", "Pereira", "Pinheiro", "Ramos",
              "Ribeiro", "Rocha", "Rodrigues", "Santana", "Santos", "Silva", "Sousa", "Teixeira", "Vieira"]
RUAS = ["das Flores", "do Sol", "Santos Dumont", "Barão de Studart", "Dom Luís", "da Paz", "13 de Maio"]
BAIRROS = ["Aldeota", "Benfica", "Centro", "Fátima", "Messejana", "Meireles", "Parangaba", "Papicu"]


class CifraDeCpf:
    """Mesmo esquema do patient-service: duas chaves derivadas do segredo, cada uma com um rótulo."""

    def __init__(self, segredo):
        if len(segredo) < 32:
            raise SystemExit("CPF_SEGREDO precisa ter no mínimo 32 caracteres")
        mestre = segredo.encode("utf-8")
        self.chave_cifra = hmac.new(mestre, b"healthsys:cpf:cifra", hashlib.sha256).digest()
        self.chave_indice = hmac.new(mestre, b"healthsys:cpf:indice", hashlib.sha256).digest()

    def cifrar(self, cpf):
        iv = os.urandom(12)
        cifrado = AESGCM(self.chave_cifra).encrypt(iv, cpf.encode("utf-8"), None)  # texto + etiqueta de 16 bytes
        return "v1:" + base64.b64encode(iv + cifrado).decode("ascii")

    def indice(self, cpf):
        return hmac.new(self.chave_indice, cpf.encode("utf-8"), hashlib.sha256).hexdigest()


def digito_cpf(digitos):
    peso = len(digitos) + 1
    soma = sum(d * (peso - i) for i, d in enumerate(digitos))
    resto = (soma * 10) % 11
    return 0 if resto == 10 else resto


def gerar_cpf(sorteio):
    """CPF com os dois dígitos verificadores corretos (nunca com todos os dígitos iguais)."""
    while True:
        digitos = [sorteio.randrange(10) for _ in range(9)]
        if len(set(digitos)) > 1:
            break
    digitos.append(digito_cpf(digitos))
    digitos.append(digito_cpf(digitos))
    return "".join(map(str, digitos))


def sem_acento(texto):
    return unicodedata.normalize("NFKD", texto).encode("ascii", "ignore").decode().lower()


def gerar_pacientes(quantidade, agora=None, semente=2026):
    sorteio = random.Random(semente)
    agora = agora or datetime.now().replace(microsecond=0)
    hoje = agora.date()
    usados = set()
    while len(usados) < quantidade:
        cpf = gerar_cpf(sorteio)
        if cpf in usados:
            continue
        usados.add(cpf)
        nome = f"{sorteio.choice(NOMES)} {sorteio.choice(SOBRENOMES)} {sorteio.choice(SOBRENOMES)}"
        nascimento = hoje - timedelta(days=sorteio.randrange(1, 95 * 365))
        # Cadastros espalhados nos últimos 12 meses, para o relatório mensal ter o que mostrar.
        criado = agora - timedelta(seconds=sorteio.randrange(365 * 24 * 3600))
        yield (
            nome,
            cpf,
            max(nascimento, date(1930, 1, 1)),
            sorteio.choice("MF"),
            f"(85) 9{sorteio.randrange(8000, 9999)}-{sorteio.randrange(10000):04d}",
            f"{sem_acento(nome).replace(' ', '.')}.{cpf[:4]}@carga.exemplo",
            f"Rua {sorteio.choice(RUAS)}, {sorteio.randrange(1, 2000)} - {sorteio.choice(BAIRROS)}, Fortaleza/CE",
            criado,
        )


def main():
    quantidade = int(os.getenv("QUANTIDADE", "10000"))
    conexao = psycopg.connect(
        host=os.getenv("DB_HOST", "localhost"),
        port=os.getenv("DB_PORT", "5433"),
        dbname=os.getenv("DB_NAME", "healthsys_patients"),
        user=os.getenv("DB_USER", "patient_user"),
        password=os.getenv("DB_PASSWORD", "patient_pass"),
    )
    cifra = CifraDeCpf(os.getenv("CPF_SEGREDO", "healthsys-dev-cpf-troque-em-producao-0123456789"))
    colunas = "nome, cpf_cifrado, cpf_indice, data_nascimento, sexo, telefone, email, endereco, criado_em"
    inicio = datetime.now()
    with conexao, conexao.cursor() as cursor:
        # COPY não sabe ignorar CPF repetido: carrega numa tabela temporária e insere só os novos.
        cursor.execute(f"CREATE TEMP TABLE carga ON COMMIT DROP AS SELECT {colunas} FROM pacientes WHERE FALSE")
        with cursor.copy(f"COPY carga ({colunas}) FROM STDIN") as copia:
            for nome, cpf, *resto in gerar_pacientes(quantidade):
                copia.write_row((nome, cifra.cifrar(cpf), cifra.indice(cpf), *resto))
        cursor.execute(
            f"INSERT INTO pacientes ({colunas}) SELECT {colunas} FROM carga ON CONFLICT (cpf_indice) DO NOTHING")
        inseridos = cursor.rowcount
        cursor.execute("SELECT count(*) FROM pacientes")
        total = cursor.fetchone()[0]
    segundos = (datetime.now() - inicio).total_seconds()
    print(f"{inseridos} pacientes inseridos em {segundos:.1f} s. Total no cadastro: {total}.")


if __name__ == "__main__":
    main()
