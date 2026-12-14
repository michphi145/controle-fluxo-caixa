# Carrega os segredos locais do cofre do SecretManagement para a sessao atual do PowerShell.
# Nao grava nada em arquivo e nao imprime valores. Uso, com o ponto no inicio:
#   . "$projeto\scripts\definir-segredos.ps1"
# Pre-requisito: scripts\registrar-segredos.ps1 executado uma vez nesta conta do Windows.

$mapa = [ordered]@{
    "RABBITMQ_USUARIO"   = "caixa-rabbitmq-usuario"
    "RABBITMQ_SENHA"     = "caixa-rabbitmq-senha"
    "DB_PASSWORD"        = "caixa-lancamentos-db-senha"
    "OPERADOR_SENHA"     = "caixa-operador-senha"
    "CONSULTA_SENHA"     = "caixa-consulta-senha"
    "SALDO_DB_PASSWORD"  = "caixa-saldo-db-senha"
}

foreach ($variavel in $mapa.Keys) {
    $valor = Get-Secret -Name $mapa[$variavel] -Vault CaixaLocal -AsPlainText -ErrorAction Stop
    if ([string]::IsNullOrWhiteSpace($valor)) { throw "$variavel esta vazio no cofre CaixaLocal." }
    Set-Item -Path "Env:$variavel" -Value $valor
}

Write-Host "Segredos carregados nesta sessao do PowerShell. Nada foi gravado em arquivo." -ForegroundColor Green
