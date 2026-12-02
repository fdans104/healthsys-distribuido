"""
Prepara o cenário da demonstração do HealthSys (roteiro em demonstracao/LEIA-ME.md).

Usa só a API do sistema (pelo gateway) e o Mailpit, como uma pessoa faria pela tela:
  1. Cria os usuários da demonstração (Ana, Bruna, Dr. Carlos e Diego, da UPA Norte) e confirma os e-mails.
  2. Cadastra os pacientes: uma paciente NOVA para o fluxo (Joana Lima, ou outro nome se já existir)
     e três de apoio (Antônio internado na UTI-01, Pedro e Rita na fila de triagem).
  3. Registra a alergia a dipirona da paciente do fluxo.
  4. Deixa a fila de triagem limpa, só com Pedro (risco baixo) e Rita (risco médio).
  5. Ocupa a UTI-01 (monitor com sinais ao vivo) e deixa a UTI-02 livre para a internação ao vivo.
  6. Escala o Dr. Carlos e a Bruna num plantão que começa agora, já com a entrada registrada.
  7. Marca a consulta da paciente do fluxo com o Dr. Carlos (para o check-in ao vivo).

Pode rodar de novo antes de cada ensaio: o que já existe é reaproveitado e a paciente do fluxo é sempre nova.
Só usa a biblioteca padrão do Python 3.9+.

    python demonstracao/preparar_cenario.py
    python demonstracao/preparar_cenario.py --horario 14:30          # horário da consulta
    python demonstracao/preparar_cenario.py --api http://localhost:3000 --admin-senha minhaSenha
"""
import argparse
import json
import random
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta

try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except AttributeError:
    pass

NOMES_DO_FLUXO = ["Joana Lima", "Marta Rocha", "Lúcia Alves", "Clara Nunes", "Helena Dias", "Sofia Ramos",
                  "Beatriz Melo", "Laura Pinto", "Alice Costa", "Júlia Freitas"]


# ---------------------------------------------------------------- utilidades

class Falha(Exception):
    pass


def passo(texto):
    print(f"\n▶ {texto}")


def ok(texto):
    print(f"  ✔ {texto}")


def aviso(texto):
    print(f"  ⚠ {texto}")


def cpf_valido(nove_digitos):
    """Completa 9 dígitos com os 2 verificadores do CPF."""
    d = [int(c) for c in nove_digitos]
    for tamanho in (9, 10):
        soma = sum(v * (tamanho + 1 - i) for i, v in enumerate(d[:tamanho]))
        resto = soma * 10 % 11
        d.append(0 if resto == 10 else resto)
    return "".join(map(str, d))


def cpf_aleatorio():
    while True:
        base = "".join(random.choice("0123456789") for _ in range(9))
        if len(set(base)) > 1:
            return cpf_valido(base)


def formatar_cpf(c):
    return f"{c[:3]}.{c[3:6]}.{c[6:9]}-{c[9:]}"


def iso(dt):
    return dt.strftime("%Y-%m-%dT%H:%M:%S")


def proximo_minuto_redondo(dt, passo_min):
    dt = dt.replace(second=0, microsecond=0) + timedelta(minutes=1)
    resto = dt.minute % passo_min
    return dt + timedelta(minutes=(passo_min - resto) % passo_min)


class Api:
    def __init__(self, base):
        self.base = base.rstrip("/")

    def chamar(self, metodo, caminho, token=None, corpo=None):
        dados = json.dumps(corpo).encode() if corpo is not None else None
        req = urllib.request.Request(self.base + caminho, data=dados, method=metodo)
        req.add_header("Accept", "application/json")
        if dados is not None:
            req.add_header("Content-Type", "application/json")
        if token:
            req.add_header("Authorization", f"Bearer {token}")
        try:
            with urllib.request.urlopen(req, timeout=20) as r:
                texto = r.read().decode()
                return r.status, (json.loads(texto) if texto else None)
        except urllib.error.HTTPError as e:
            texto = e.read().decode(errors="replace")
            try:
                return e.code, json.loads(texto)
            except ValueError:
                return e.code, {"detail": texto[:300]}
        except urllib.error.URLError as e:
            raise Falha(f"Sem resposta de {self.base}{caminho}: {e.reason}. O sistema está no ar?")

    def exigir(self, metodo, caminho, token=None, corpo=None, aceitos=(200, 201, 204)):
        status, resp = self.chamar(metodo, caminho, token, corpo)
        if status not in aceitos:
            raise Falha(f"{metodo} {caminho} respondeu {status}: {detalhe(resp)}")
        return resp


def detalhe(resp):
    if isinstance(resp, dict):
        partes = [str(resp.get("detail") or resp.get("title") or "")]
        if resp.get("erros"):
            partes.append(json.dumps(resp["erros"], ensure_ascii=False))
        return " ".join(p for p in partes if p)
    return str(resp)


# ---------------------------------------------------------------- usuários

def token_de_confirmacao(mailpit, email):
    """Procura no Mailpit o e-mail de confirmação mais recente enviado para o endereço."""
    with urllib.request.urlopen(f"{mailpit}/api/v1/messages?limit=200", timeout=10) as r:
        mensagens = json.loads(r.read().decode()).get("messages", [])
    for m in mensagens:  # o Mailpit lista da mais nova para a mais antiga
        if any(t.get("Address", "").lower() == email for t in m.get("To", [])):
            with urllib.request.urlopen(f"{mailpit}/api/v1/message/{m['ID']}", timeout=10) as r:
                corpo = json.loads(r.read().decode())
            achou = re.search(r"verificar-email\?token=([A-Za-z0-9_-]+)", (corpo.get("Text") or "") + (corpo.get("HTML") or ""))
            if achou:
                return achou.group(1)
    return None


def confirmar_email(api, mailpit, email):
    for tentativa in range(2):
        try:
            token = token_de_confirmacao(mailpit, email)
        except (urllib.error.URLError, OSError) as e:
            raise Falha(f"Não consegui abrir o Mailpit em {mailpit} ({e}). Confirme o e-mail de {email} pela tela.")
        if token:
            status, _ = api.chamar("POST", "/api/v1/auth/verificar-email", corpo={"token": token})
            if status == 204:
                return
        # link vencido ou e-mail ainda não chegou: pede outro e espera
        api.chamar("POST", "/api/v1/auth/reenviar-verificacao", corpo={"email": email})
        time.sleep(3)
    raise Falha(f"Não consegui confirmar o e-mail de {email}. Abra o Mailpit ({mailpit}) e clique no link.")


def garantir_usuario(api, mailpit, admin_token, dados, senha):
    email = dados["email"]
    status, resp = api.chamar("POST", "/api/v1/auth/login", corpo={"email": email, "senha": senha})
    if status == 200:
        return resp
    if status == 401:
        corpo = dict(dados, senha=senha)
        st, r = api.chamar("POST", "/api/v1/usuarios", admin_token, corpo)
        if st == 409:
            # já existe com outra senha (ou o registro profissional está em uso): alinha os dados e a senha
            usuarios = api.exigir("GET", "/api/v1/usuarios", admin_token)
            existente = next((u for u in usuarios if u["email"].lower() == email), None)
            if not existente:
                raise Falha(f"Não consegui cadastrar {email}: {detalhe(r)}")
            api.exigir("PUT", f"/api/v1/usuarios/{existente['id']}", admin_token, corpo)
            if not existente.get("ativo", True):
                api.exigir("PUT", f"/api/v1/usuarios/{existente['id']}/ativo", admin_token, {"ativo": True})
        elif st != 201:
            raise Falha(f"Não consegui cadastrar {email}: {st} {detalhe(r)}")
        status, resp = api.chamar("POST", "/api/v1/auth/login", corpo={"email": email, "senha": senha})
    if status == 403 and isinstance(resp, dict) and resp.get("codigo") == "EMAIL_NAO_VERIFICADO":
        confirmar_email(api, mailpit, email)
        status, resp = api.chamar("POST", "/api/v1/auth/login", corpo={"email": email, "senha": senha})
    if status != 200:
        raise Falha(f"Login de {email} falhou: {status} {detalhe(resp)}")
    return resp


# ---------------------------------------------------------------- pacientes

def buscar_paciente(api, token, busca):
    pagina = api.exigir("GET", "/api/v1/pacientes?busca=" + urllib.parse.quote(busca) + "&size=20", token)
    return pagina["conteudo"]


def garantir_paciente(api, token, dados):
    achados = buscar_paciente(api, token, dados["cpf"])
    if achados:
        return achados[0]
    return api.exigir("POST", "/api/v1/pacientes", token, dados)


def nova_paciente_do_fluxo(api, token):
    for nome in NOMES_DO_FLUXO:
        if not any(p["nome"] == nome for p in buscar_paciente(api, token, nome)):
            break
    else:
        nome = f"{NOMES_DO_FLUXO[0]} {datetime.now():%H%M}"
    cpf = cpf_aleatorio()
    return api.exigir("POST", "/api/v1/pacientes", token, {
        "nome": nome, "cpf": cpf, "dataNascimento": "1968-03-12", "sexo": "F",
        "telefone": "(85) 98888-1234", "email": "paciente.demo@exemplo.com",
        "endereco": "Rua das Acácias, 45 - Fortaleza/CE",
    })


# ---------------------------------------------------------------- triagem

ATIVAS = ("PENDENTE", "EM_ATENDIMENTO")


def triagens_ativas(api, token):
    todas = api.exigir("GET", "/api/v1/triagens", token)
    return [t for t in todas if t.get("status") in ATIVAS]


def garantir_na_fila(api, ana, bruna, carlos, paciente, queixa, risco, sinais):
    st, triagem = api.chamar("POST", "/api/v1/triagens", ana,
                             {"pacienteId": paciente["id"], "queixaPrincipal": queixa, "modalidade": "PRESENCIAL"})
    if st == 409:
        triagem = next(t for t in triagens_ativas(api, bruna) if t["pacienteId"] == paciente["id"])
    elif st != 201:
        raise Falha(f"Não consegui abrir a triagem de {paciente['nome']}: {st} {detalhe(triagem)}")
    triagem = api.exigir("GET", f"/api/v1/triagens/{triagem['id']}", bruna)
    if triagem["status"] == "EM_ATENDIMENTO":
        # ficou "em atendimento" num ensaio anterior: o médico devolve à fila
        triagem = api.exigir("PUT", f"/api/v1/triagens/{triagem['id']}/status", carlos,
                             {"status": "PENDENTE", "versao": triagem["versao"]})
    if not triagem.get("classificacaoRisco"):
        api.exigir("PUT", f"/api/v1/triagens/{triagem['id']}/avaliacao", bruna,
                   dict(sinais, classificacaoRisco=risco, versao=triagem["versao"]))


# ---------------------------------------------------------------- leitos

def leito(api, token, codigo):
    for l in api.exigir("GET", "/api/v1/leitos", token):
        if l["codigo"] == codigo:
            return l
    raise Falha(f"Leito {codigo} não encontrado no Hospital Central.")


def deixar_livre(api, bruna, codigo):
    l = leito(api, bruna, codigo)
    if l["status"] == "OCUPADO":
        l = api.exigir("PUT", f"/api/v1/leitos/{l['id']}/liberar", bruna, {"versao": l["versao"]})
    if l["status"] == "HIGIENIZACAO":
        l = api.exigir("PUT", f"/api/v1/leitos/{l['id']}/higienizado", bruna, {"versao": l["versao"]})
    return l


def comando_simulador(texto):
    try:
        subprocess.run(["docker", "exec", "healthsys-mosquitto", "mosquitto_pub", "-t",
                        "healthsys/simulador/comando", "-m", texto],
                       check=True, capture_output=True, timeout=15)
        return True
    except (OSError, subprocess.SubprocessError):
        return False


# ---------------------------------------------------------------- plantões

def garantir_plantao(api, admin, profissional, setor):
    agora = datetime.now()
    usuario = profissional["usuario"]
    plantoes = api.exigir("GET", "/api/v1/agenda/plantoes?inicio={}&fim={}&profissionalId={}".format(
        urllib.parse.quote(iso(agora - timedelta(hours=24))), urllib.parse.quote(iso(agora + timedelta(hours=24))),
        usuario["id"]), admin)

    # Serve um plantão que já começou (ou começa em até 60 min, quando a entrada abre) e dura mais 1 hora.
    daqui_uma_hora = agora + timedelta(hours=1)

    def serve(p):
        return datetime.fromisoformat(p["inicio"]) <= daqui_uma_hora < datetime.fromisoformat(p["fim"])

    candidatos = [p for p in plantoes if serve(p)]
    plantao = next((p for p in candidatos if p["status"] in ("PRESENTE", "PREVISTO", "AUSENTE")), None)
    if not plantao and candidatos:
        raise Falha(f"{usuario['nome']} já tem um plantão encerrado neste horário. Remova-o na aba Escala.")
    if not plantao:
        inicio = proximo_minuto_redondo(agora, 5)
        st, plantao = api.chamar("POST", "/api/v1/agenda/plantoes", admin, {
            "profissionalId": usuario["id"], "setor": setor,
            "inicio": iso(inicio), "fim": iso(inicio + timedelta(hours=8))})
        if st != 201:
            raise Falha(f"Não consegui escalar {usuario['nome']}: {st} {detalhe(plantao)}")
    if plantao["status"] in ("PREVISTO", "AUSENTE"):  # atrasado ainda registra a entrada
        plantao = api.exigir("PUT", f"/api/v1/agenda/plantoes/{plantao['id']}/entrada", profissional["token"])
    return plantao


# ---------------------------------------------------------------- consulta

def marcar_consulta(api, ana, paciente, medico_id, inicio):
    for tentativa in range(8):
        quando = inicio + timedelta(minutes=10 * tentativa)
        st, resp = api.chamar("POST", "/api/v1/agenda/consultas", ana, {
            "pacienteId": paciente["id"], "medicoId": medico_id, "sala": "CONS-01",
            "inicio": iso(quando), "duracaoMinutos": 30})
        if st == 201:
            return resp
        if st != 409:
            raise Falha(f"Não consegui marcar a consulta: {st} {detalhe(resp)}")
    raise Falha("Não achei horário livre para a consulta (médico ou sala ocupados).")


# ---------------------------------------------------------------- principal

def main():
    ap = argparse.ArgumentParser(description="Prepara o cenário da demonstração do HealthSys.")
    ap.add_argument("--api", default="http://localhost:8080", help="gateway ou site (padrão: http://localhost:8080)")
    ap.add_argument("--mailpit", default="http://localhost:8025")
    ap.add_argument("--admin-email", default="admin@healthsys.com")
    ap.add_argument("--admin-senha", default="admin123")
    ap.add_argument("--senha", default="Demo@2026", help="senha dos usuários da demonstração")
    ap.add_argument("--horario", help="horário da consulta (HH:MM, hoje). Padrão: daqui a 30 minutos")
    ap.add_argument("--manter-fila", action="store_true", help="não cancela as triagens que já estão na fila")
    args = ap.parse_args()

    api = Api(args.api)
    mailpit = args.mailpit.rstrip("/")

    passo("Conferindo o sistema")
    admin = api.exigir("POST", "/api/v1/auth/login", corpo={"email": args.admin_email, "senha": args.admin_senha})
    admin_token = admin["token"]
    ok(f"Login do administrador ({args.admin_email})")

    unidades = api.exigir("GET", "/api/v1/unidades", admin_token)
    upa = next((u for u in unidades if u["nome"] == "UPA Norte" and u["ativo"]), None)
    if not upa:
        raise Falha("Unidade 'UPA Norte' não encontrada (ela é criada pela migração V4 do auth-service).")

    passo("Usuários da demonstração")
    especificacao = {
        "ana": {"nome": "Ana Ribeiro", "email": "ana.recepcao@healthsys.demo", "perfil": "RECEPCIONISTA"},
        "bruna": {"nome": "Bruna Martins", "email": "bruna.enfermagem@healthsys.demo", "perfil": "ENFERMEIRO",
                  "registroProfissional": "900101", "ufRegistro": "CE", "especialidade": "Urgência e emergência"},
        "carlos": {"nome": "Dr. Carlos Mendes", "email": "carlos.medico@healthsys.demo", "perfil": "MEDICO",
                   "registroProfissional": "900201", "ufRegistro": "CE", "especialidade": "Cardiologia"},
        "diego": {"nome": "Diego Souza", "email": "diego.upa@healthsys.demo", "perfil": "ENFERMEIRO",
                  "registroProfissional": "900102", "ufRegistro": "CE", "unidadeId": upa["id"]},
    }
    sessoes = {}
    for chave, dados in especificacao.items():
        sessoes[chave] = garantir_usuario(api, mailpit, admin_token, dados, args.senha)
        ok(f"{dados['nome']} ({dados['perfil']}) pronto para entrar")
    ana, bruna, carlos = (sessoes[k]["token"] for k in ("ana", "bruna", "carlos"))

    passo("Pacientes")
    antonio = garantir_paciente(api, ana, {
        "nome": "Antônio Ferreira", "cpf": cpf_valido("731049261"), "dataNascimento": "1951-07-22", "sexo": "M",
        "telefone": "(85) 98888-2001", "endereco": "Av. Beira Mar, 1200 - Fortaleza/CE"})
    pedro = garantir_paciente(api, ana, {
        "nome": "Pedro Alves", "cpf": cpf_valido("528317604"), "dataNascimento": "1995-01-30", "sexo": "M",
        "telefone": "(85) 98888-2002"})
    rita = garantir_paciente(api, ana, {
        "nome": "Rita Gomes", "cpf": cpf_valido("619284035"), "dataNascimento": "1982-10-05", "sexo": "F",
        "telefone": "(85) 98888-2003"})
    ok("Pacientes de apoio: Antônio Ferreira, Pedro Alves e Rita Gomes")
    joana = nova_paciente_do_fluxo(api, ana)
    ok(f"Paciente do fluxo: {joana['nome']} (CPF {formatar_cpf(joana['cpf'])})")
    api.exigir("POST", f"/api/v1/pacientes/{joana['id']}/alergias", bruna, {"descricao": "Dipirona"})
    ok("Alergia a dipirona registrada pela Bruna")

    total = api.exigir("GET", "/api/v1/pacientes?size=1", ana)["totalElementos"]
    if total < 10000:
        aviso(f"Só {total} pacientes cadastrados. Para a busca entre 10 mil: docker compose run --rm --build seed-pacientes")
    else:
        ok(f"{total} pacientes cadastrados (busca com volume)")

    passo("Fila de triagem")
    if not args.manter_fila:
        canceladas = 0
        for t in triagens_ativas(api, bruna):
            if t["pacienteId"] in (pedro["id"], rita["id"]):
                continue
            st, _ = api.chamar("PUT", f"/api/v1/triagens/{t['id']}/status", ana,
                               {"status": "CANCELADA", "versao": t["versao"]})
            canceladas += st == 200
        if canceladas:
            ok(f"{canceladas} triagem(ns) de ensaios anteriores cancelada(s)")
    garantir_na_fila(api, ana, bruna, carlos, pedro, "Dor de garganta há 2 dias", "BAIXO",
                     {"sintomas": "Dor ao engolir, sem febre", "pressaoArterial": "120/80", "temperatura": 36.9,
                      "frequenciaCardiaca": 78, "saturacao": 98})
    garantir_na_fila(api, ana, bruna, carlos, rita, "Febre e dor no corpo", "MEDIO",
                     {"sintomas": "Febre desde ontem, mialgia", "pressaoArterial": "130/85", "temperatura": 38.4,
                      "frequenciaCardiaca": 96, "saturacao": 96})
    ok("Na fila: Pedro (risco baixo) e Rita (risco médio). A paciente do fluxo vai passar à frente ao ser classificada como crítica")

    passo("Leitos")
    uti01 = leito(api, bruna, "UTI-01")
    if uti01["status"] == "OCUPADO" and uti01.get("pacienteId") != antonio["id"]:
        uti01 = deixar_livre(api, bruna, "UTI-01")
    elif uti01["status"] == "HIGIENIZACAO":
        uti01 = deixar_livre(api, bruna, "UTI-01")
    if uti01["status"] == "LIVRE":
        st, r = api.chamar("PUT", f"/api/v1/leitos/{uti01['id']}/ocupar", bruna,
                           {"pacienteId": antonio["id"], "versao": uti01["versao"]})
        if st != 200:
            aviso(f"Não consegui internar o Antônio na UTI-01: {detalhe(r)}")
    ok("UTI-01 ocupada pelo Antônio Ferreira (monitor com sinais ao vivo)")
    deixar_livre(api, bruna, "UTI-02")
    ok("UTI-02 livre para a internação ao vivo")
    if comando_simulador("normalizar UTI-01") and comando_simulador("normalizar UTI-02"):
        ok("Simulador IoT com UTI-01 e UTI-02 em sinais normais")
    else:
        aviso("Não consegui falar com o simulador (docker exec). Sem problema se ele estiver rodando normalmente")

    passo("Escala de plantão")
    for chave, setor in (("carlos", "EMERGENCIA"), ("bruna", "EMERGENCIA")):
        p = garantir_plantao(api, admin_token, sessoes[chave], setor)
        ok(f"{p['profissionalNome']}: {setor}, {p['inicio'][11:16]} às {p['fim'][11:16]}, entrada registrada")

    passo("Consulta para o check-in")
    if args.horario:
        h, m = map(int, args.horario.split(":"))
        inicio = datetime.now().replace(hour=h, minute=m, second=0, microsecond=0)
        if inicio <= datetime.now():
            raise Falha(f"O horário {args.horario} já passou. Use um horário futuro.")
    else:
        inicio = proximo_minuto_redondo(datetime.now() + timedelta(minutes=30), 5)
    consulta = marcar_consulta(api, ana, joana, sessoes["carlos"]["usuario"]["id"], inicio)
    hora = consulta["inicio"][11:16]
    ok(f"{joana['nome']} com o Dr. Carlos às {hora}, sala CONS-01 (código de check-in {consulta['codigoCheckin']})")
    abre = (datetime.fromisoformat(consulta["inicio"]) - timedelta(minutes=60)).strftime("%H:%M")
    fecha = (datetime.fromisoformat(consulta["inicio"]) + timedelta(minutes=15)).strftime("%H:%M")

    print("\n" + "=" * 72)
    print("CENÁRIO PRONTO")
    print("=" * 72)
    print(f"\nSite: http://localhost:3000   ·   senha de todos os usuários abaixo: {args.senha}\n")
    print("  Janela 1 · Recepção    ana.recepcao@healthsys.demo")
    print("  Janela 2 · Enfermagem  bruna.enfermagem@healthsys.demo")
    print("  Janela 3 · Médico      carlos.medico@healthsys.demo")
    print(f"  Janela 4 · Admin       {args.admin_email}  (senha do administrador)")
    print("  Extra · UPA Norte      diego.upa@healthsys.demo")
    print(f"\nPaciente do fluxo: {joana['nome']}  ·  CPF {formatar_cpf(joana['cpf'])}  ·  alergia a dipirona")
    print(f"Consulta: {hora} com o Dr. Carlos (check-in aceito das {abre} às {fecha})")
    print(f"Para o teste de conflito: tente outra consulta com o Dr. Carlos às {hora}")
    print("Internação ao vivo: leito UTI-02  ·  monitor já ativo: UTI-01 (Antônio)")
    print("\nNo terminal, durante a apresentação:")
    print('  docker exec healthsys-mosquitto mosquitto_pub -t healthsys/simulador/comando -m "piorar UTI-02"')
    print("  docker compose stop record-service      (e depois: docker compose start record-service)")
    print(f"\n⚠ O check-in só funciona até as {fecha}. Se a apresentação for depois, rode de novo com --horario HH:MM.")


if __name__ == "__main__":
    try:
        main()
    except Falha as e:
        print(f"\n✖ {e}")
        sys.exit(1)
    except KeyboardInterrupt:
        sys.exit(130)
