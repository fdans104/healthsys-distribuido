# =====================================================================================
# HealthSys - verificação automática do sistema (pelo terminal, sem abrir o site)
#
# Testa, pela API, o que a ficha de avaliação e o documento de requisitos pedem:
# login, perfis, confirmação de e-mail, pacientes, conflito de edição (RN54), triagem,
# ficha clínica, mensagens (RF17), notificações via Kafka, WebSocket (RNF06), gRPC (RNF04),
# exportações, health checks e o site. No fim, junta os diagnósticos do Docker.
#
# Como rodar (com o sistema no ar), na pasta do projeto:
#   powershell -ExecutionPolicy Bypass -File .\verificar-sistema.ps1
# Resultado: relatorio-verificacao.txt (mande esse arquivo para conferência).
# =====================================================================================
param(
    [string]$Base = "http://localhost:3000",
    [string]$Mailpit = "http://localhost:8025",
    [string]$AdminEmail = "admin@healthsys.com",
    [string]$AdminSenha = "admin123"
)

$ErrorActionPreference = "Continue"
$ProgressPreference = "SilentlyContinue"
[Net.ServicePointManager]::Expect100Continue = $false

$relatorio = Join-Path (Get-Location) "relatorio-verificacao.txt"
$linhas = New-Object System.Collections.Generic.List[string]
$script:ok = 0
$script:falhas = 0
$script:pulados = 0

function Escrever([string]$texto) {
    Write-Host $texto
    $linhas.Add($texto) | Out-Null
}

function Resultado([string]$nome, [bool]$passou, [string]$detalhe = "") {
    if ($passou) {
        $script:ok++
        Escrever "  [OK]     $nome"
    } else {
        $script:falhas++
        Escrever "  [FALHOU] $nome"
        if ($detalhe) { Escrever "           -> $detalhe" }
    }
}

function Pulado([string]$nome, [string]$motivo) {
    $script:pulados++
    Escrever "  [PULADO] $nome ($motivo)"
}

function Secao([string]$titulo) {
    Escrever ""
    Escrever "== $titulo =="
}

function DeJson([string]$texto) {
    if ([string]::IsNullOrWhiteSpace($texto)) { return $null }
    try { return $texto | ConvertFrom-Json } catch { return $null }
}

function Resumo($r) {
    $t = $r.Texto
    if ($null -eq $t) { $t = "" }
    if ($t.Length -gt 400) { $t = $t.Substring(0, 400) + "..." }
    return "HTTP $($r.Status): $t"
}

# Chamada HTTP que nunca "explode": devolve Status (0 = sem resposta), Texto e Json.
function Chamar([string]$metodo, [string]$caminho, $corpo = $null, [string]$token = $null, [string]$url = $null) {
    if (-not $url) { $url = "$Base$caminho" }
    $headers = @{}
    if ($token) { $headers["Authorization"] = "Bearer $token" }
    $params = @{ Uri = $url; Method = $metodo; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 60 }
    if ($null -ne $corpo) {
        $json = $corpo | ConvertTo-Json -Depth 10 -Compress
        $params["Body"] = [Text.Encoding]::UTF8.GetBytes($json)
        $params["ContentType"] = "application/json; charset=utf-8"
    }
    try {
        $r = Invoke-WebRequest @params
        $texto = [Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray())
        return [pscustomobject]@{ Status = [int]$r.StatusCode; Texto = $texto; Json = (DeJson $texto) }
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if ($null -eq $resp) {
            return [pscustomobject]@{ Status = 0; Texto = $_.Exception.Message; Json = $null }
        }
        $texto = ""
        try {
            $leitor = New-Object IO.StreamReader($resp.GetResponseStream(), [Text.Encoding]::UTF8)
            $texto = $leitor.ReadToEnd()
        } catch { }
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Texto = $texto; Json = (DeJson $texto) }
    } catch {
        return [pscustomobject]@{ Status = 0; Texto = $_.Exception.Message; Json = $null }
    }
}

function Login([string]$email, [string]$senha) {
    $r = Chamar "POST" "/api/v1/auth/login" @{ email = $email; senha = $senha }
    if ($r.Status -eq 200 -and $r.Json.token) { return $r.Json.token }
    return $null
}

# CPF válido aleatório (para não repetir entre execuções).
function NovoCpf() {
    $rnd = New-Object System.Random
    $n = @()
    for ($i = 0; $i -lt 9; $i++) { $n += $rnd.Next(0, 10) }
    if (($n | Select-Object -Unique).Count -eq 1) { $n[0] = ($n[0] + 1) % 10 }
    $soma = 0; for ($i = 0; $i -lt 9; $i++) { $soma += $n[$i] * (10 - $i) }
    $d1 = 11 - ($soma % 11); if ($d1 -ge 10) { $d1 = 0 }
    $n += $d1
    $soma = 0; for ($i = 0; $i -lt 10; $i++) { $soma += $n[$i] * (11 - $i) }
    $d2 = 11 - ($soma % 11); if ($d2 -ge 10) { $d2 = 0 }
    $n += $d2
    return ($n -join "")
}

# Confirma o e-mail de uma conta nova pelo link que chegou no Mailpit.
function ConfirmarEmail([string]$email) {
    for ($tentativa = 0; $tentativa -lt 10; $tentativa++) {
        $busca = Chamar "GET" "" $null $null "$Mailpit/api/v1/search?query=$([Uri]::EscapeDataString("to:$email"))"
        if ($busca.Status -eq 200 -and $busca.Json.messages -and $busca.Json.messages.Count -gt 0) {
            $id = $busca.Json.messages[0].ID
            $msg = Chamar "GET" "" $null $null "$Mailpit/api/v1/message/$id"
            $conteudo = "$($msg.Json.Text) $($msg.Json.HTML)"
            $m = [regex]::Match($conteudo, "verificar-email\?token=([A-Za-z0-9_\-%.~]+)")
            if ($m.Success) {
                $tok = [Uri]::UnescapeDataString($m.Groups[1].Value)
                $r = Chamar "POST" "/api/v1/auth/verificar-email" @{ token = $tok }
                return ($r.Status -eq 204 -or $r.Status -eq 200)
            }
        }
        Start-Sleep -Seconds 2
    }
    return $false
}

# ---------- WebSocket (RNF06) ----------
function AbrirWebSocket([string]$token) {
    $wsUrl = ($Base -replace "^http", "ws") + "/api/v1/notificacoes/ws"
    $ws = New-Object System.Net.WebSockets.ClientWebSocket
    try {
        $ws.ConnectAsync([Uri]$wsUrl, [Threading.CancellationToken]::None).Wait(15000) | Out-Null
        if ($ws.State -ne [System.Net.WebSockets.WebSocketState]::Open) { return $null }
        $json = @{ tipo = "autenticar"; token = $token } | ConvertTo-Json -Compress
        $bytes = [Text.Encoding]::UTF8.GetBytes($json)
        $ws.SendAsync([ArraySegment[byte]]::new($bytes), [System.Net.WebSockets.WebSocketMessageType]::Text, $true,
            [Threading.CancellationToken]::None).Wait(5000) | Out-Null
        return $ws
    } catch {
        return $null
    }
}

# Espera até $segundos por uma mensagem do tipo pedido (ignora os "ping"). Devolve o JSON ou $null.
function EsperarNoWebSocket($ws, [string]$tipo, [int]$segundos) {
    if ($null -eq $ws) { return $null }
    $limite = (Get-Date).AddSeconds($segundos)
    $buffer = New-Object byte[] 65536
    while ((Get-Date) -lt $limite -and $ws.State -eq [System.Net.WebSockets.WebSocketState]::Open) {
        $texto = New-Object Text.StringBuilder
        $restante = [int]([Math]::Max(1, ($limite - (Get-Date)).TotalMilliseconds))
        $cts = New-Object Threading.CancellationTokenSource($restante)
        try {
            do {
                $tarefa = $ws.ReceiveAsync([ArraySegment[byte]]::new($buffer), $cts.Token)
                $tarefa.Wait()
                $r = $tarefa.Result
                [void]$texto.Append([Text.Encoding]::UTF8.GetString($buffer, 0, $r.Count))
            } while (-not $r.EndOfMessage)
        } catch {
            return $null
        }
        $msg = DeJson $texto.ToString()
        if ($msg -and $msg.tipo -eq $tipo) { return $msg }
    }
    return $null
}

# =====================================================================================
$inicio = Get-Date
$sufixo = Get-Date -Format "MMddHHmmss"
Escrever "HealthSys - verificação automática - $($inicio.ToString('dd/MM/yyyy HH:mm:ss'))"
Escrever "Site: $Base   Mailpit: $Mailpit"

# ---------- 1. Containers e health checks ----------
Secao "1. Serviços no ar (health checks do Actuator, RNF15)"
$saude = @(
    @{ nome = "api-gateway (8080)"; url = "http://localhost:8080/actuator/health" },
    @{ nome = "auth-service (8081)"; url = "http://localhost:8081/actuator/health" },
    @{ nome = "notification-service (8085)"; url = "http://localhost:8085/actuator/health" },
    @{ nome = "monitoring-service (8086)"; url = "http://localhost:8086/actuator/health" }
)
foreach ($s in $saude) {
    $r = Chamar "GET" "" $null $null $s.url
    if ($r.Status -eq 0 -and $s.nome -like "monitoring*") { Pulado $s.nome "desligado"; continue }
    Resultado "$($s.nome) responde UP" ($r.Status -eq 200 -and $r.Texto -match '"UP"') (Resumo $r)
}
$site = Chamar "GET" "/"
Resultado "Site (frontend) abre em $Base" ($site.Status -eq 200) (Resumo $site)
$sw = Chamar "GET" "/sw.js"
Resultado "Service worker do modo offline publicado (/sw.js)" ($sw.Status -eq 200 -and $sw.Texto -match "healthsys") (Resumo $sw)

# ---------- 2. Autenticação ----------
Secao "2. Autenticação e autorização (RF01, RF02, JWT)"
$tokAdmin = Login $AdminEmail $AdminSenha
Resultado "Login do administrador devolve token JWT" ($null -ne $tokAdmin)
if (-not $tokAdmin) {
    Escrever "  Sem o login do administrador não dá para continuar. Confira se o auth-service está no ar."
} else {
    $eu = Chamar "GET" "/api/v1/auth/me" $null $tokAdmin
    Resultado "GET /auth/me com token" ($eu.Status -eq 200 -and $eu.Json.perfil -eq "ADMIN") (Resumo $eu)
    $errado = Chamar "POST" "/api/v1/auth/login" @{ email = $AdminEmail; senha = "senha-errada-123" }
    Resultado "Senha errada é recusada (401)" ($errado.Status -eq 401) (Resumo $errado)
    $semToken = Chamar "GET" "/api/v1/pacientes"
    Resultado "Sem token o gateway barra (401)" ($semToken.Status -eq 401) (Resumo $semToken)
    $esqueci = Chamar "POST" "/api/v1/auth/esqueci-senha" @{ email = $AdminEmail }
    Resultado "Recuperação de senha aceita o pedido (202)" ($esqueci.Status -eq 202) (Resumo $esqueci)

    # Usuários de teste
    $senha = "Senha@12345"
    $usuarios = @(
        @{ chave = "recep"; nome = "Recep Teste $sufixo"; email = "recep$sufixo@teste.com"; perfil = "RECEPCIONISTA" },
        @{ chave = "med"; nome = "Dra. Teste $sufixo"; email = "medico$sufixo@teste.com"; perfil = "MEDICO";
           registroProfissional = "9$($sufixo.Substring(4))"; ufRegistro = "CE"; especialidade = "Clínica Geral" },
        @{ chave = "enf"; nome = "Enf. Teste $sufixo"; email = "enfermeiro$sufixo@teste.com"; perfil = "ENFERMEIRO";
           registroProfissional = "8$($sufixo.Substring(4))"; ufRegistro = "CE" }
    )
    $tokens = @{}
    $ids = @{}
    foreach ($u in $usuarios) {
        $corpo = @{ nome = $u.nome; email = $u.email; senha = $senha; perfil = $u.perfil }
        if ($u.registroProfissional) {
            $corpo["registroProfissional"] = $u.registroProfissional
            $corpo["ufRegistro"] = $u.ufRegistro
            if ($u.especialidade) { $corpo["especialidade"] = $u.especialidade }
        }
        $c = Chamar "POST" "/api/v1/usuarios" $corpo $tokAdmin
        Resultado "ADMIN cadastra $($u.perfil)" ($c.Status -eq 201) (Resumo $c)
        if ($c.Status -eq 201) { $ids[$u.chave] = $c.Json.id }
        if ($u.chave -eq "recep") {
            $antes = Chamar "POST" "/api/v1/auth/login" @{ email = $u.email; senha = $senha }
            Resultado "Conta nova não entra antes de confirmar o e-mail (403)" ($antes.Status -eq 403) (Resumo $antes)
        }
        $confirmou = ConfirmarEmail $u.email
        Resultado "Confirmação de e-mail de $($u.perfil) pelo link do Mailpit" $confirmou "o e-mail não chegou ao Mailpit ou o link falhou"
        $tokens[$u.chave] = Login $u.email $senha
        Resultado "Login de $($u.perfil)" ($null -ne $tokens[$u.chave])
    }
    $dup = Chamar "POST" "/api/v1/usuarios" @{ nome = "Dup"; email = $usuarios[0].email; senha = $senha; perfil = "RECEPCIONISTA" } $tokAdmin
    Resultado "E-mail repetido é recusado (409, RN02)" ($dup.Status -eq 409) (Resumo $dup)
    $naoAdmin = Chamar "GET" "/api/v1/usuarios" $null $tokens["med"]
    Resultado "Médico não gerencia usuários (403, RN06)" ($naoAdmin.Status -eq 403) (Resumo $naoAdmin)

    # ---------- 3. Pacientes ----------
    Secao "3. Pacientes (RF03 a RF05, upload, exportação, Kafka)"
    $cpf = NovoCpf
    $pac = Chamar "POST" "/api/v1/pacientes" @{ nome = "Paciente Teste $sufixo"; cpf = $cpf; dataNascimento = "1985-03-20"; sexo = "F"; telefone = "(85) 98888-0000" } $tokens["recep"]
    Resultado "Recepção cadastra paciente (201)" ($pac.Status -eq 201) (Resumo $pac)
    $pacId = $pac.Json.id
    $medCadastra = Chamar "POST" "/api/v1/pacientes" @{ nome = "X"; cpf = (NovoCpf); dataNascimento = "1990-01-01"; sexo = "M" } $tokens["med"]
    Resultado "Médico não cadastra paciente (403)" ($medCadastra.Status -eq 403) (Resumo $medCadastra)
    $invalido = Chamar "POST" "/api/v1/pacientes" @{ nome = ""; cpf = "123"; sexo = "M" } $tokens["recep"]
    Resultado "Dados inválidos são recusados (400, RN09)" ($invalido.Status -eq 400) (Resumo $invalido)
    $busca = Chamar "GET" "/api/v1/pacientes?busca=Teste%20$sufixo&page=0&size=20" $null $tokens["enf"]
    Resultado "Busca por nome encontra o paciente (RF04)" ($busca.Status -eq 200 -and $busca.Json.totalElementos -ge 1) (Resumo $busca)
    if ($pacId) {
        $um = Chamar "GET" "/api/v1/pacientes/$pacId" $null $tokens["enf"]
        Resultado "Consulta por id" ($um.Status -eq 200) (Resumo $um)
        $versao = $um.Json.versao
        $corpoEdicao = @{ nome = "Paciente Teste $sufixo Editado"; cpf = $cpf; dataNascimento = "1985-03-20"; sexo = "F"; telefone = "(85) 97777-0000"; versao = $versao }
        $ed = Chamar "PUT" "/api/v1/pacientes/$pacId" $corpoEdicao $tokens["recep"]
        Resultado "Recepção atualiza o paciente (RF05)" ($ed.Status -eq 200) (Resumo $ed)
        $conflito = Chamar "PUT" "/api/v1/pacientes/$pacId" $corpoEdicao $tokens["recep"]
        Resultado "Edição com versão antiga é recusada (409, RN54)" ($conflito.Status -eq 409) (Resumo $conflito)
        $csv = Chamar "GET" "/api/v1/pacientes/exportar.csv?busca=Teste" $null $tokens["recep"]
        Resultado "Exportação CSV" ($csv.Status -eq 200) "HTTP $($csv.Status)"
        $pdf = Chamar "GET" "/api/v1/pacientes/$pacId/ficha.pdf" $null $tokens["med"]
        Resultado "Ficha em PDF" ($pdf.Status -eq 200 -and $pdf.Texto.StartsWith("%PDF")) "HTTP $($pdf.Status)"
        $adminClinico = Chamar "GET" "/api/v1/pacientes/$pacId/historico" $null $tokAdmin
        Resultado "Administrador não vê dado clínico (403, RN18)" ($adminClinico.Status -eq 403) (Resumo $adminClinico)
        # LGPD: CPF cifrado no banco continua achável pelo CPF completo; todo acesso fica registrado.
        $porCpf = Chamar "GET" "/api/v1/pacientes?busca=$cpf&page=0&size=20" $null $tokens["recep"]
        Resultado "Busca pelo CPF completo (CPF cifrado no banco)" ($porCpf.Status -eq 200 -and $porCpf.Json.totalElementos -eq 1) (Resumo $porCpf)
        $recepProntuario = Chamar "GET" "/api/v1/prontuarios/$pacId" $null $tokens["recep"]
        Resultado "Recepção não abre o prontuário (403)" ($recepProntuario.Status -eq 403) (Resumo $recepProntuario)
        $acessos = Chamar "GET" "/api/v1/pacientes/$pacId/acessos" $null $tokAdmin
        $negadoAdmin = @($acessos.Json | Where-Object { $_.negado -and $_.recurso -eq "FICHA_CLINICA" }).Count -ge 1
        Resultado "Registro de acessos mostra a tentativa bloqueada (LGPD)" ($acessos.Status -eq 200 -and $negadoAdmin) (Resumo $acessos)
        $acessosPront = Chamar "GET" "/api/v1/prontuarios/$pacId/acessos" $null $tokAdmin
        $negadoRecep = @($acessosPront.Json | Where-Object { $_.negado -and $_.usuarioPerfil -eq "RECEPCIONISTA" }).Count -ge 1
        Resultado "Registro de acessos ao prontuário mostra a recepção bloqueada" ($acessosPront.Status -eq 200 -and $negadoRecep) (Resumo $acessosPront)
        $medAcessos = Chamar "GET" "/api/v1/pacientes/$pacId/acessos" $null $tokens["med"]
        Resultado "Só o administrador consulta o registro de acessos (403)" ($medAcessos.Status -eq 403) (Resumo $medAcessos)
    }

    # ---------- 4. WebSocket + Kafka ----------
    Secao "4. Tempo real por WebSocket (RNF06) e eventos do Kafka (RF18)"
    $wsEnf = AbrirWebSocket $tokens["enf"]
    $conectado = EsperarNoWebSocket $wsEnf "conectado" 15
    Resultado "WebSocket do enfermeiro conecta e autentica" ($null -ne $conectado) "sem resposta 'conectado' em /api/v1/notificacoes/ws"
    $wsFalso = AbrirWebSocket "token-invalido"
    $recusado = ($null -eq (EsperarNoWebSocket $wsFalso "conectado" 5))
    Resultado "WebSocket com token inválido é recusado" $recusado

    # ---------- 5. Triagem ----------
    Secao "5. Triagem e classificação de risco (RF14 a RF16)"
    $tri = $null
    if ($pacId) {
        $tri = Chamar "POST" "/api/v1/triagens" @{ pacienteId = $pacId; queixaPrincipal = "Dor no peito há 1 hora" } $tokens["recep"]
        Resultado "Recepção abre a triagem" ($tri.Status -eq 201 -or $tri.Status -eq 200) (Resumo $tri)
        $aviso = EsperarNoWebSocket $wsEnf "notificacao" 25
        Resultado "Enfermeiro recebe o aviso na hora pelo WebSocket (Kafka -> notificação)" ($null -ne $aviso) "nenhuma notificação em 25 s"
    }
    if ($tri -and $tri.Json.id) {
        $tid = $tri.Json.id
        $semRisco = Chamar "PUT" "/api/v1/triagens/$tid/status" @{ status = "EM_ATENDIMENTO"; versao = $tri.Json.versao } $tokens["med"]
        Resultado "Não chama sem classificação de risco (RN39)" ($semRisco.Status -ge 400) (Resumo $semRisco)
        $recepAvalia = Chamar "PUT" "/api/v1/triagens/$tid/avaliacao" @{ sintomas = "x"; classificacaoRisco = "ALTO"; versao = $tri.Json.versao } $tokens["recep"]
        Resultado "Recepção não avalia (403)" ($recepAvalia.Status -eq 403) (Resumo $recepAvalia)
        $av = Chamar "PUT" "/api/v1/triagens/$tid/avaliacao" @{ sintomas = "Dor torácica"; pressaoArterial = "150/95"; temperatura = 36.9; frequenciaCardiaca = 110; saturacao = 95; classificacaoRisco = "CRITICO"; versao = $tri.Json.versao } $tokens["enf"]
        Resultado "Enfermeiro classifica o risco como CRITICO" ($av.Status -eq 200) (Resumo $av)
        $riscoInvalido = Chamar "PUT" "/api/v1/triagens/$tid/avaliacao" @{ sintomas = "x"; classificacaoRisco = "URGENTISSIMO"; versao = $av.Json.versao } $tokens["enf"]
        Resultado "Risco fora de Baixo/Médio/Alto/Crítico é recusado (RN38)" ($riscoInvalido.Status -eq 400) (Resumo $riscoInvalido)
        $chama = Chamar "PUT" "/api/v1/triagens/$tid/status" @{ status = "EM_ATENDIMENTO"; versao = $av.Json.versao } $tokens["med"]
        Resultado "Médico chama para atendimento" ($chama.Status -eq 200) (Resumo $chama)
        $fim = Chamar "PUT" "/api/v1/triagens/$tid/status" @{ status = "FINALIZADA"; versao = $chama.Json.versao } $tokens["med"]
        Resultado "Médico finaliza" ($fim.Status -eq 200) (Resumo $fim)
        $volta = Chamar "PUT" "/api/v1/triagens/$tid/status" @{ status = "PENDENTE"; versao = $fim.Json.versao } $tokens["med"]
        Resultado "Finalizada não volta para Pendente (RN40)" ($volta.Status -eq 409 -or $volta.Status -eq 400) (Resumo $volta)
        $porStatus = Chamar "GET" "/api/v1/triagens?status=FINALIZADA" $null $tokens["enf"]
        Resultado "Consulta triagens por status" ($porStatus.Status -eq 200) (Resumo $porStatus)
    }

    # ---------- 6. Ficha clínica ----------
    Secao "6. Ficha clínica (RF06 a RF09) e perfis"
    if ($pacId) {
        $al = Chamar "POST" "/api/v1/pacientes/$pacId/alergias" @{ descricao = "Dipirona" } $tokens["enf"]
        Resultado "Enfermeiro registra alergia (RF08)" ($al.Status -eq 201 -or $al.Status -eq 200) (Resumo $al)
        $hoje = (Get-Date).ToString("yyyy-MM-dd")
        $vac = Chamar "POST" "/api/v1/pacientes/$pacId/vacinas" @{ nomeVacina = "Hepatite B"; dataAplicacao = $hoje; dose = "1a dose" } $tokens["enf"]
        Resultado "Enfermeiro registra vacina (RF09)" ($vac.Status -eq 201 -or $vac.Status -eq 200) (Resumo $vac)
        $agora = (Get-Date).AddMinutes(-5).ToString("yyyy-MM-ddTHH:mm")
        $atMed = Chamar "POST" "/api/v1/pacientes/$pacId/atendimentos" @{ tipo = "CONSULTA"; data = $agora; observacoes = "Consulta de teste" } $tokens["med"]
        Resultado "Médico registra atendimento CONSULTA (RF06)" ($atMed.Status -eq 201 -or $atMed.Status -eq 200) (Resumo $atMed)
        $atEnf = Chamar "POST" "/api/v1/pacientes/$pacId/atendimentos" @{ tipo = "ENFERMAGEM"; data = $agora; observacoes = "Curativo" } $tokens["enf"]
        Resultado "Enfermeiro registra atendimento de ENFERMAGEM" ($atEnf.Status -eq 201 -or $atEnf.Status -eq 200) (Resumo $atEnf)
        $atErrado = Chamar "POST" "/api/v1/pacientes/$pacId/atendimentos" @{ tipo = "CONSULTA"; data = $agora } $tokens["enf"]
        Resultado "Enfermeiro não registra CONSULTA médica (403)" ($atErrado.Status -eq 403) (Resumo $atErrado)
        $hist = Chamar "GET" "/api/v1/pacientes/$pacId/historico" $null $tokens["med"]
        Resultado "Histórico clínico em ordem cronológica (RF07)" ($hist.Status -eq 200 -and @($hist.Json).Count -ge 3) (Resumo $hist)
        $recepHist = Chamar "GET" "/api/v1/pacientes/$pacId/historico" $null $tokens["recep"]
        Resultado "Recepção não vê o histórico clínico (403)" ($recepHist.Status -eq 403) (Resumo $recepHist)

        $pront = Chamar "GET" "/api/v1/prontuarios/$pacId" $null $tokens["med"]
        if ($pront.Status -eq 503 -or $pront.Status -eq 0) {
            Pulado "Prontuário eletrônico (RF10 a RF13)" "record-service desligado"
        } else {
            Resultado "Prontuário eletrônico abre (RF10)" ($pront.Status -eq 200) (Resumo $pront)
            $cons = Chamar "POST" "/api/v1/prontuarios/$pacId/consultas" @{ data = $agora; motivo = "Dor"; avaliacao = "Estável"; diagnostico = "Teste"; conduta = "Observação" } $tokens["med"]
            Resultado "Médico registra consulta no prontuário (RF11)" ($cons.Status -eq 201 -or $cons.Status -eq 200) (Resumo $cons)
            $ex = Chamar "POST" "/api/v1/prontuarios/$pacId/exames" @{ nome = "Hemograma completo"; tipo = "LABORATORIAL" } $tokens["med"]
            Resultado "Médico solicita exame (RF12)" ($ex.Status -eq 201 -or $ex.Status -eq 200) (Resumo $ex)
            $med = Chamar "POST" "/api/v1/prontuarios/$pacId/medicamentos" @{ nome = "Dipirona"; dosagem = "500 mg"; via = "ORAL"; frequencia = "de 6 em 6 horas"; dataInicio = $hoje } $tokens["med"]
            Resultado "Médico prescreve medicamento (RF13)" ($med.Status -eq 201 -or $med.Status -eq 200) (Resumo $med)
        }
    }

    # ---------- 7. Mensagens ----------
    Secao "7. Mensagens entre profissionais (RF17) e gRPC (RNF04)"
    if ($ids["enf"] -and $ids["med"]) {
        $msg = Chamar "POST" "/api/v1/mensagens" @{ destinatarioId = $ids["enf"]; texto = "Teste automático: pode avaliar o paciente?"; pacienteId = $pacId; pacienteNome = "Paciente Teste $sufixo" } $tokens["med"]
        Resultado "Médico envia mensagem ao enfermeiro (confere o destinatário por gRPC)" ($msg.Status -eq 201) (Resumo $msg)
        if ($msg.Status -eq 201) {
            $chegou = EsperarNoWebSocket $wsEnf "mensagem" 10
            Resultado "Mensagem chega na hora pelo WebSocket" ($null -ne $chegou) "nada recebido em 10 s"
            $naoLidas = Chamar "GET" "/api/v1/mensagens/nao-lidas" $null $tokens["enf"]
            Resultado "Contador de não lidas do enfermeiro" ($naoLidas.Status -eq 200 -and $naoLidas.Json.total -ge 1) (Resumo $naoLidas)
            $caixa = Chamar "GET" "/api/v1/mensagens/conversas" $null $tokens["enf"]
            Resultado "Caixa de entrada mostra a conversa" ($caixa.Status -eq 200 -and @($caixa.Json).Count -ge 1) (Resumo $caixa)
            $conv = Chamar "GET" "/api/v1/mensagens/com/$($ids['med'])" $null $tokens["enf"]
            Resultado "Histórico da conversa" ($conv.Status -eq 200 -and @($conv.Json).Count -ge 1) (Resumo $conv)
            $resp = Chamar "POST" "/api/v1/mensagens" @{ destinatarioId = $ids["med"]; texto = "Já estou indo." } $tokens["enf"]
            Resultado "Enfermeiro responde" ($resp.Status -eq 201) (Resumo $resp)
        }
        $recepMsg = Chamar "POST" "/api/v1/mensagens" @{ destinatarioId = $ids["med"]; texto = "Oi" } $tokens["recep"]
        Resultado "Recepção não usa as mensagens (403, RN42)" ($recepMsg.Status -eq 403) (Resumo $recepMsg)
        $paraRecep = Chamar "POST" "/api/v1/mensagens" @{ destinatarioId = $ids["recep"]; texto = "Oi" } $tokens["med"]
        Resultado "Não envia para quem não é profissional de saúde (404, RN43)" ($paraRecep.Status -eq 404) (Resumo $paraRecep)
    }

    # ---------- 8. Notificações e relatórios ----------
    Secao "8. Notificações e relatórios (RF18 a RF20)"
    $notifs = Chamar "GET" "/api/v1/notificacoes" $null $tokens["enf"]
    Resultado "Enfermeiro consulta as notificações" ($notifs.Status -eq 200 -and @($notifs.Json).Count -ge 1) (Resumo $notifs)
    $notifMed = Chamar "GET" "/api/v1/notificacoes" $null $tokens["med"]
    $temCritico = $false
    foreach ($n in @($notifMed.Json)) { if ($n.gravidade -eq "CRITICO") { $temCritico = $true } }
    Resultado "Médico recebeu o alerta de risco CRÍTICO" $temCritico (Resumo $notifMed)
    $hojeIso = (Get-Date).ToString("yyyy-MM-dd")
    $relTri = Chamar "GET" "/api/v1/triagens/relatorio?inicio=$hojeIso&fim=$hojeIso" $null $tokens["med"]
    Resultado "Relatório de triagens (RF20)" ($relTri.Status -eq 200) (Resumo $relTri)
    $relPac = Chamar "GET" "/api/v1/pacientes/relatorio?inicio=$hojeIso&fim=$hojeIso" $null $tokAdmin
    Resultado "Relatório de pacientes (ADMIN)" ($relPac.Status -eq 200) (Resumo $relPac)
    $profs = Chamar "GET" "/api/v1/profissionais" $null $tokens["recep"]
    Resultado "Lista de profissionais (para agenda e mensagens)" ($profs.Status -eq 200 -and @($profs.Json).Count -ge 2) (Resumo $profs)
    $leitos = Chamar "GET" "/api/v1/leitos/ocupacao" $null $tokens["enf"]
    if ($leitos.Status -eq 503 -or $leitos.Status -eq 0) { Pulado "Painel de leitos" "monitoring-service desligado" }
    else { Resultado "Painel de ocupação dos leitos" ($leitos.Status -eq 200) (Resumo $leitos) }

    foreach ($w in @($wsEnf, $wsFalso)) { if ($w) { try { $w.Dispose() } catch { } } }
}

# ---------- Resumo ----------
Secao "RESUMO"
Escrever "  OK: $($script:ok)   FALHOU: $($script:falhas)   PULADO: $($script:pulados)   (tempo: $([int]((Get-Date) - $inicio).TotalSeconds) s)"
Escrever "  O modo offline (RF22) roda no navegador e é testado pela tela (F12 > Network > Offline)."

# ---------- Diagnóstico do Docker ----------
Secao "DIAGNÓSTICO (para conferência)"
Escrever "--- docker compose ps ---"
(docker compose ps -a 2>&1 | Out-String) -split "`n" | ForEach-Object { $linhas.Add($_.TrimEnd()) | Out-Null }
Escrever "--- notification-service alcança o gRPC do auth-service (porta 9091)? ---"
(docker compose exec -T notification-service sh -c "nc -zv -w 3 auth-service 9091" 2>&1 | Out-String) -split "`n" | ForEach-Object { $linhas.Add($_.TrimEnd()) | Out-Null }
Escrever "--- auth-service: linhas sobre gRPC e erros ---"
(docker compose logs auth-service 2>&1 | Select-String "gRPC|grpc|Profissionais|ERROR|Exception" | Select-Object -Last 40 | Out-String) -split "`n" | ForEach-Object { $linhas.Add($_.TrimEnd()) | Out-Null }
Escrever "--- notification-service: últimas linhas de aviso e erro ---"
(docker compose logs notification-service 2>&1 | Select-String "WARN|ERROR|Exception|gRPC|Caused by" | Select-String -NotMatch "NOT_COORDINATOR|NotCoordinator" | Select-Object -Last 60 | Out-String) -split "`n" | ForEach-Object { $linhas.Add($_.TrimEnd()) | Out-Null }
Escrever "--- outros serviços: erros ---"
foreach ($s in @("api-gateway", "patient-service", "triage-service")) {
    $linhas.Add(">> $s") | Out-Null
    (docker compose logs $s 2>&1 | Select-String "ERROR|APPLICATION FAILED" | Select-Object -Last 15 | Out-String) -split "`n" | ForEach-Object { $linhas.Add($_.TrimEnd()) | Out-Null }
}

[IO.File]::WriteAllLines($relatorio, $linhas, (New-Object Text.UTF8Encoding($false)))
Write-Host ""
Write-Host "Relatório salvo em: $relatorio"
