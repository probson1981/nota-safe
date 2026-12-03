# Política de Privacidade — NotaSafe

**Última atualização:** 2026-12-03

O **NotaSafe** trata dados financeiros pessoais e imagens de notas fiscais seguindo rigorosamente os princípios de **Privacy by Design** e minimização da **Lei Geral de Proteção de Dados Pessoais (LGPD — Lei nº 13.709/2018)**.

## 1. Operação 100% On-Device (Zero Rede)
- O aplicativo **não declara a permissão `INTERNET`** no `AndroidManifest.xml`.
- Isso garante tecnicamente, no nível do sistema operacional Android, que **nenhum valor, estabelecimento, nota fiscal ou foto sai do dispositivo**.

## 2. Descarte Imediato de Imagens OCR (Minimização — Art. 6º, III)
- Fotos capturadas pela câmera (CameraX) são gravadas temporariamente no cache privado do app e **apagadas imediatamente em bloco `finally`** assim que o Google ML Kit conclui a extração de texto local.
- Fotos selecionadas via **Android Photo Picker** recebem apenas permissão temporária de leitura para aquela imagem específica (sem permissão de acesso à galeria completa).

## 3. Permissões Utilizadas (Menor Privilégio)
- `CAMERA` (`required="false"`): usada exclusivamente quando o usuário abre o scanner de cupons fiscais.
- `POST_NOTIFICATIONS` (Android 13+): solicitada apenas quando o usuário ativa um lembrete de vencimento de conta.

## 4. Proteção de Exibição, Backups e Eliminação (Art. 18, VI)
- **`FLAG_SECURE` ativo por padrão:** oculta a miniatura dos gastos no seletor de aplicativos recentes e bloqueia capturas de tela (configurável pelo usuário no diálogo de Privacidade).
- **Zero backup automático:** nuvem e transferência entre aparelhos (D2D) estão bloqueadas (`allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml`).
- **Direito de eliminação imediata:** na barra superior do app, toque no ícone de **Privacidade e Segurança** e selecione **"Apagar todos os gastos"**.
