# Spike de viabilidade do QA9 (CSV x histórico oficial).
# Somente leitura: usa apenas chamadas GET. Não altera o repositório nem o banco.
#
# Uso (com $cred, usuário operador, e $credSaldo, usuário consulta, já definidos na sessão):
#   .\spike-viabilidade-csv.ps1 -Inicio 2026-12-12 -Fim 2026-12-13 -Saida "<pasta de evidência>"
#
# Limitação conhecida: as duas leituras (Lançamentos e Saldo) não são um recorte único.
# Se houver lançamentos novos entre as chamadas, a comparação pode divergir por isso,
# e não por erro de cálculo. O horário de início de cada leitura é registrado no arquivo.

param(
    [Parameter(Mandatory = $true)][string]$Inicio,
    [Parameter(Mandatory = $true)][string]$Fim,
    [Parameter(Mandatory = $true)][string]$Saida
)

$momento = Get-Date -Format "yyyy-MM-ddTHH:mm:ss"

$lanc = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/v1/lancamentos?inicio=$Inicio&fim=$Fim" `
    -Headers @{ Authorization = "Basic $cred" }
$horaLanc = Get-Date -Format "HH:mm:ss"

$saldo = Invoke-RestMethod -Uri "http://127.0.0.1:8082/api/v1/movimentos-diarios?inicio=$Inicio&fim=$Fim" `
    -Headers @{ Authorization = "Basic $credSaldo" }
$horaSaldo = Get-Date -Format "HH:mm:ss"

# Totais por data calculados a partir dos lançamentos oficiais, incluindo dias sem movimento.
$dias = @()
for ($d = [datetime]$Inicio; $d -le [datetime]$Fim; $d = $d.AddDays(1)) {
    $dias += $d.ToString("yyyy-MM-dd")
}

$csvTotais = foreach ($dia in $dias) {
    $do = @($lanc | Where-Object { $_.dataReferencia -eq $dia })
    $c = [long](($do | Where-Object { $_.tipo -eq 'CREDITO' } | Measure-Object valorCentavos -Sum).Sum)
    $db = [long](($do | Where-Object { $_.tipo -eq 'DEBITO' } | Measure-Object valorCentavos -Sum).Sum)
    [pscustomobject]@{ data = $dia; creditos = $c; debitos = $db; liquido = ($c - $db) }
}

# Comparação com o movimento diário do Saldo.
$resultado = foreach ($t in $csvTotais) {
    $s = $saldo | Where-Object { "$($_.data)" -eq $t.data }
    $liqSaldo = if ($s) { [long]$s.movimentoLiquidoCentavos } else { $null }
    [pscustomobject]@{
        data            = $t.data
        liquido_csv     = $t.liquido
        liquido_saldo   = $liqSaldo
        confere         = ($liqSaldo -eq $t.liquido)
    }
}

$linhas = @()
$linhas += "Spike de viabilidade do QA9 | período $Inicio a $Fim | captura iniciada em $momento"
$linhas += "Leitura de Lançamentos às $horaLanc; leitura de Saldo às $horaSaldo"
$linhas += ""
$linhas += "Totais por data (a partir dos lançamentos oficiais):"
$linhas += ($csvTotais | Format-Table -AutoSize | Out-String)
$linhas += "Comparação com o movimento diário do Saldo:"
$linhas += ($resultado | Format-Table -AutoSize | Out-String)

$divergentes = @($resultado | Where-Object { -not $_.confere })
$linhas += "Dias divergentes: $($divergentes.Count) de $($resultado.Count)"

$arquivo = Join-Path $Saida "spike-viabilidade-csv-$($Inicio)-a-$($Fim).txt"
$linhas | Out-File $arquivo -Encoding utf8
Get-Content $arquivo
