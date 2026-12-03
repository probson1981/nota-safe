# Política de Segurança — NotaSafe

O **NotaSafe** implementa controles inspirados no padrão **OWASP MASVS (Mobile Application Security Verification Standard)** adaptados para proteção de dados financeiros pessoais armazenados localmente.

## 1. Modelo de Sandbox e Isolamento
1. **Zero Permissão `INTERNET`:** impossibilita exfiltração de dados por rede no nível do kernel Android.
2. **Android Application Sandbox:** banco SQLite (Room) e preferências (DataStore) gravados exclusivamente na pasta privada `/data/data/dev.notasafe/`, com backup em nuvem e D2D explicitamente desativados (`data_extraction_rules.xml`, `backup_rules.xml`).
3. **Menor Privilégio:** apenas `MainActivity` exportada e `WorkManagerInitializer` substituído por inicialização controlada via `HiltWorkerFactory`.

## 2. Controles Implementados
- **Proteção de Tela (`FLAG_SECURE`):** ativada por padrão na `MainActivity` via DataStore, impedindo vazamento de valores financeiros em capturas de tela ou na miniatura de aplicativos recentes.
- **Cofre Biométrico Opcional (`BiometricPrompt` + `BiometricManager`):** suporta `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` com degradação graciosa em dispositivos ou emuladores sem digital/PIN cadastrados.
- **Anti-Tapjacking:** `window.decorView.filterTouchesWhenObscured = true` descarta toques quando há janelas sobrepostas.
- **Notificações Privadas (`VISIBILITY_PRIVATE`):** na tela bloqueada do Android, exibe apenas texto genérico (`setPublicVersion`), ocultando estabelecimento e valor da conta pendente.
- **Sanitização Defensiva (`ExpenseValidator`):** remove caracteres de controle ISO, limita comprimentos de texto e valida limites numéricos antes da gravação no SQLite.
- **Anti-SQL Injection (Room):** todas as consultas em `ExpenseDao` utilizam parâmetros tipados e valores em centavos (`Long`).
- **Endurecimento de Release (`proguard-rules.pro`):** R8 ativo (`isMinifyEnabled = true`, `isShrinkResources = true`) e remoção de chamadas `android.util.Log` em builds de produção.
- **Cadeia de Suprimentos:** `Dependabot` configurado semanalmente para Gradle e GitHub Actions.

## 3. Evolução para Produção Corporativa
- Caso evolua para sincronização em nuvem no futuro, recomenda-se cifragem do banco local com **SQLCipher** usando chave protegida pelo **Android Keystore (StrongBox/TEE)** e atestação com **Google Play Integrity API**.

## 4. Divulgação Responsável
Caso encontre qualquer vulnerabilidade neste projeto, abra uma *Security Advisory* privada no repositório ou entre em contato com o mantenedor antes da divulgação pública.
