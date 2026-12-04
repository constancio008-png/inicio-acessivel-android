# Canais de atualização do Android Space

## Canais disponíveis

### Estável — versões oficiais
- Canal padrão para novas instalações.
- Recebe somente versões oficiais.
- Prioriza estabilidade, compatibilidade e preservação dos dados.
- Recomendado para a maioria das pessoas.

### Desenvolvimento — beta e alfa
- Adesão manual dentro da Central de Atualizações.
- Recebe compilações antecipadas.
- Alfa: testes internos e mudanças ainda instáveis.
- Beta: testes mais amplos, com novidades e riscos conhecidos.
- A interface deve avisar que podem ocorrer falhas ou mudanças.
- Todos os APKs devem usar a mesma applicationId e a chave de assinatura permanente para permitir atualização sobre a instalação existente.

## Comportamento
- A preferência do canal é salva localmente.
- Canal padrão: stable.
- A tela Atualizações permite escolher estável ou desenvolvimento.
- A URL do manifesto muda conforme a seleção.
- A mudança de canal força nova consulta.
- O manifesto de desenvolvimento fica sem URL de APK até que uma compilação beta/alfa seja realmente publicada.

## Publicação
- Versões oficiais são publicadas pela branch main e atualizam updates/latest.json.
- Versões experimentais são publicadas pela branch developer-versions e atualizam o manifesto dessa branch.
- versionCodes devem crescer globalmente entre canais para evitar downgrade ou colisão.
- A pipeline de desenvolvimento só atualiza o manifesto depois de validar APK, assinatura permanente e SHA-256.
- Nunca publicar manifesto apontando para APK inexistente.
