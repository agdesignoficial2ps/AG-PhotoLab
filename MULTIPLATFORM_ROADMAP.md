# AG-PhotoLab — Plano multiplataforma

## Objetivo
Manter a identidade visual e compartilhar o máximo possível das ferramentas do AG-PhotoLab entre Android, Windows, iOS e iPadOS. Cada plataforma terá uma interface adaptada ao tamanho da tela e aos recursos do dispositivo.

## Estratégia técnica
Evoluir gradualmente o projeto Android atual para Kotlin Multiplatform com Compose Multiplatform, preservando a versão Android funcional durante a migração.

### Código compartilhado
- Interface e componentes visuais reutilizáveis.
- Modelos de ajustes, presets, categorias e catálogo de LUTs.
- Leitura e validação de arquivos .cube, quando compatível com a implementação comum.
- Parâmetros de edição, projetos e operações não dependentes do sistema operacional.

### Adaptadores específicos por plataforma
- Android: Photo Picker, armazenamento, câmera e integrações Android.
- Windows: seleção de arquivos, caminhos, aceleração gráfica e empacotamento instalável.
- iOS/iPadOS: Photos Picker, permissões, armazenamento e integração com APIs Apple.
- IA e vídeo: motores de inferência, decodificação e exportação escolhidos/testados em cada plataforma. Recursos que dependam de um modelo ou acelerador específico poderão ter diferenças entre dispositivos.

## Etapas de desenvolvimento
1. **Proteger a versão Android:** manter o APK atual compilando e criar uma base de testes para os recursos compartilháveis.
2. **Extrair o núcleo comum:** separar LUTs, presets, modelos de ajustes e processamento independente de plataforma.
3. **Windows:** criar o aplicativo desktop instalável, adaptar a interface para mouse/teclado e testar importação/exportação.
4. **iOS/iPadOS:** habilitar o destino Apple, adaptar seleção de mídia e armazenamento e preparar assinatura/distribuição pela App Store.
5. **Paridade de recursos:** portar e validar máscaras, IA, edição de fotos, LUTs e fluxo de vídeo em cada sistema.
6. **Projetos sincronizados:** planejar sincronização entre dispositivos como etapa posterior, com armazenamento e autenticação próprios.

## Critérios de conclusão
- Não anunciar um recurso como pronto até que tenha sido executado e testado na plataforma correspondente.
- Não simular processamento de vídeo ou IA quando o motor real ainda não estiver integrado.
- Preservar os projetos e arquivos do usuário durante importação, edição e exportação.

## Observações importantes
- O projeto atual é Android nativo com Kotlin/Jetpack Compose. A migração será incremental; o APK Android não se transforma automaticamente em um programa Windows ou iOS.
- A compilação e assinatura final para iPhone/iPad exigem ambiente Apple com Xcode e credenciais de distribuição. O desenvolvimento compartilhado pode avançar antes disso, mas a validação e publicação Apple precisam desse ambiente.
- Windows e iOS terão a mesma identidade e o máximo de recursos compartilhados, mas integrações de sistema, aceleração e alguns motores de IA/vídeo podem exigir implementações específicas.
