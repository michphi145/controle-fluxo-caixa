# Registra os segredos locais no cofre do SecretManagement. Rode uma vez por conta do Windows.
# Os valores sao digitados no Read-Host e guardados criptografados pelo SecretStore, em %LOCALAPPDATA%.
# Nada disso vai para o repositorio. A senha mestra do cofre e pedida pelo proprio SecretStore.

Install-Module Microsoft.PowerShell.SecretManagement, Microsoft.PowerShell.SecretStore -Scope CurrentUser -Repository PSGallery -Force

Register-SecretVault -Name CaixaLocal -ModuleName Microsoft.PowerShell.SecretStore -DefaultVault -ErrorAction SilentlyContinue
# Destrava o cofre uma vez para esta sessao. Digite a senha mestra quando pedido.
Unlock-SecretStore

$segredos = [ordered]@{
    "caixa-rabbitmq-usuario"       = "Usuario do RabbitMQ (local)"
    "caixa-rabbitmq-senha"         = "Senha do RabbitMQ (local)"
    "caixa-lancamentos-db-senha"   = "Senha do banco de Lancamentos (local)"
    "caixa-operador-senha"         = "Senha do operador (local)"
    "caixa-consulta-senha"         = "Senha da consulta (local)"
    "caixa-saldo-db-senha"         = "Senha do banco do Saldo (legado, local)"
}
foreach ($nome in $segredos.Keys) {
    Set-Secret -Name $nome -Vault CaixaLocal -Secret (Read-Host $segredos[$nome] -AsSecureString) -ErrorAction Stop
}
Write-Host "Segredos registrados no cofre CaixaLocal." -ForegroundColor Green
