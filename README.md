# PietroFiles

Gerenciador de arquivos nativo para Android 7.0 ou mais recente, com interface em português.

## Uso

Abra o app, toque em **Escolher pasta** e confirme o acesso no seletor do Android. Para selecionar outra pasta, use o ícone **Escolher outra pasta** na barra superior.

Se o seletor do Android mostrar apenas **Recentes**, abra o menu de três pontos, toque em **Mostrar armazenamento interno** e escolha o dispositivo no menu lateral.

- No ícone **Tema** na barra superior, escolha **Claro**, **Escuro** ou **Sistema** (padrão). A escolha fica salva. Em **Sistema**, o PietroFiles segue a aparência definida no Android.
- Em **Tema → Cor de destaque**, escolha se quer personalizar o tema claro ou escuro e selecione uma cor na paleta. Cada tema salva sua própria cor. Em **Sistema**, o app aplica a cor correspondente à aparência ativa. Escolha **Padrão (roxo)** para restaurar a cor original daquele tema.
- Na paleta de um tema, abra **Seletor visual** para ajustar matiz, saturação e luminosidade pelas barras. Confira a prévia ao vivo e toque em **Salvar** para aplicar a cor ao tema escolhido. Use **Copiar HEX** para copiar o código da prévia ou **Colar HEX** para carregar um código de seis dígitos da área de transferência. A colagem atualiza a prévia e as barras. Toque em **Salvar** para aplicar a cor colada.
- Em **Cores recentes**, reutilize até oito cores salvas nos temas claro e escuro. O histórico é compartilhado entre os temas, com a cor salva mais recentemente em primeiro lugar. Toque em uma cor para carregar a prévia e em **Salvar** para aplicá-la. Para remover uma cor específica, toque no **×** ao lado dela e confirme em **Remover**. Com o seletor aberto, toque em **Desfazer** várias vezes para restaurar as cores removidas, começando pela remoção mais recente. Cada cor volta à posição anterior. Toque em **Refazer** para reaplicar as remoções desfeitas, uma por vez. Uma nova remoção descarta os passos disponíveis em **Refazer**. Use **Limpar histórico** e confirme para remover as cores recentes dos dois temas e manter as cores que já estão aplicadas.
- Na paleta de um tema, toque em **Código HEX** e digite uma cor como `#3A6FD8`. O código aceita seis dígitos, com ou sem `#`. A prévia e os botões principais usam a cor informada. O app ajusta a tonalidade de textos e ícones quando necessário para manter o contraste.
- Toque em uma subpasta para navegar. Use o caminho na parte superior ou o botão Voltar para subir um nível.
- Busque por nome na pasta atual ou ordene por nome, data de modificação ou tamanho.
- Toque em um arquivo para abri-lo com um app compatível. Use o menu de três pontos para compartilhar, renomear, excluir, copiar ou mover.
- Para copiar um arquivo, escolha **Copiar para outra pasta**, navegue até o destino dentro da pasta autorizada e toque em **Colar**.
- Para mover um arquivo, escolha **Mover para outra pasta**, navegue até uma pasta diferente dentro da pasta autorizada e toque em **Mover aqui**. Se já houver um item com o mesmo nome no destino, escolha outra pasta ou renomeie um dos itens.

### Pastas favoritas

- No menu de três pontos de uma pasta, toque em **Adicionar aos favoritos**.
- Abra **Favoritos** na barra superior e toque em uma pasta para acessá-la. Use **Favoritar pasta atual** para salvar a pasta aberta.
- Toque em **Ordenar** e escolha **Ordenar de A a Z** ou **Ordenar de Z a A** para salvar a ordem dos atalhos. Depois, você ainda pode mudar a ordem manualmente.
- Em **Ordenar**, escolha **Mais recentes primeiro** ou **Mais antigos primeiro** para usar a data em que cada atalho foi adicionado. Os favoritos de versões que ainda não registravam essa data mantêm a ordem entre si. Eles aparecem no fim em **Mais recentes primeiro** e no início em **Mais antigos primeiro**.
- Em **Ordenar**, escolha **Último acesso mais recente** ou **Último acesso mais antigo** para ordenar pelo momento em que cada pasta favorita foi aberta com sucesso no PietroFiles. Atalhos sem acesso registrado ficam no fim e mantêm a ordem entre si.
- Em **Ordenar**, escolha **Mais acessadas primeiro** ou **Menos acessadas primeiro** para ordenar pelo total de vezes que cada pasta favorita foi aberta com sucesso no app. **Menos acessadas primeiro** começa pelas pastas com zero acessos registrados. Pastas com a mesma contagem mantêm a ordem entre si.
- Em **Ordenar**, escolha **Maiores primeiro** ou **Menores primeiro** para somar os tamanhos dos arquivos de cada pasta favorita e de suas subpastas. Pastas cujo tamanho total estiver indisponível ficam no fim.
- Em **Ordenar**, escolha **Mais arquivos primeiro** ou **Menos arquivos primeiro** para contar os arquivos de cada pasta favorita, incluindo os das subpastas. Pastas cuja contagem estiver indisponível ficam no fim.
- Em **Ordenar**, escolha **Mais subpastas primeiro** ou **Menos subpastas primeiro** para contar as subpastas em todos os níveis, inclusive as vazias. Pastas cuja contagem estiver indisponível ficam no fim.
- Em **Ordenar**, escolha **Modificadas mais recentemente** ou **Modificadas há mais tempo** para usar a data da última modificação da própria pasta, informada pelo Android. Pastas sem data disponível ficam no fim.
- Em **Ordenar**, escolha **Criadas mais recentemente** ou **Criadas há mais tempo** para usar a data registrada quando uma pasta é criada no PietroFiles. O PietroFiles registra essa data para pastas criadas no app desde a inclusão da ordenação por criação. Pastas sem data registrada ficam no fim e mantêm a ordem entre si.
- Em **Ordenar**, escolha **Caminho completo de A a Z** ou **Caminho completo de Z a A** para comparar desde a raiz autorizada até a pasta favorita. Pastas de mesmo nome são ordenadas pela localização, e uma pasta aparece antes das subpastas do mesmo caminho de A a Z e depois delas de Z a A.
- Em **Ordenar**, escolha **Menos profundas primeiro** ou **Mais profundas primeiro** para ordenar pelo número de níveis abaixo da raiz autorizada. Pastas na mesma profundidade mantêm a ordem entre si.
- Em **Ordenar**, escolha **Pasta pai de A a Z** ou **Pasta pai de Z a A** para usar o nome da pasta imediatamente acima de cada favorito. Favoritos com o mesmo nome de pasta pai mantêm a ordem entre si, e as raízes autorizadas ficam no fim.
- Em **Ordenar**, escolha **Pasta raiz de A a Z** ou **Pasta raiz de Z a A** para usar o nome da pasta autorizada que inicia o caminho de cada favorito. Favoritos com o mesmo nome de raiz mantêm a ordem entre si.
- Em **Ordenar**, escolha **Provedor de armazenamento de A a Z** ou **Provedor de armazenamento de Z a A** para usar o nome do provedor informado pelo Android. Favoritos com o mesmo nome de provedor mantêm a ordem entre si, e os de provedor sem nome disponível ficam no fim.
- Em **Ordenar**, escolha **Volume de armazenamento de A a Z** ou **Volume de armazenamento de Z a A** para usar o nome do volume local informado pelo Android. Favoritos com o mesmo nome de volume mantêm a ordem entre si. Favoritos cujo volume local não puder ser identificado ficam no fim.
- Em **Ordenar**, escolha **Armazenamento interno primeiro** ou **Armazenamento interno por último** para colocar no início ou no fim os favoritos em volumes locais não removíveis que o Android identifica. A ordem anterior é preservada entre esses favoritos e também entre os demais.
- Em **Ordenar**, escolha **Armazenamento externo primeiro** ou **Armazenamento externo por último** para colocar no início ou no fim os favoritos em volumes locais removíveis que o Android identifica, como cartões SD. A ordem anterior é preservada entre esses favoritos e também entre os demais.
- Em **Ordenar**, escolha **Armazenamento em nuvem primeiro** ou **Armazenamento em nuvem por último** para mover ao início ou ao fim os favoritos de provedores reconhecidos, como Google Drive, OneDrive e Nextcloud, quando eles oferecem pastas no seletor do Android. A ordem entre os favoritos reconhecidos e a ordem entre os demais são preservadas.
- Ative **Agrupar por armazenamento** em **Favoritos** para exibir seções de armazenamento interno, externo e em nuvem. Os favoritos cujo tipo não é identificado aparecem em **Outros armazenamentos**, e só aparecem seções com favoritos. Cada cabeçalho mostra quantas pastas favoritas a seção contém, inclusive quando está recolhida. Toque no cabeçalho de uma seção para recolher ou expandir seus atalhos. Use **Recolher todas as seções** ou **Expandir todas as seções** para ocultar ou mostrar os atalhos de todas as seções de uma vez. O app salva o estado de cada seção, e os atalhos seguem a ordem escolhida. Durante a edição manual, a lista fica plana e volta à exibição agrupada em **Concluir**.
- Com o agrupamento ativo, ligue **Mostrar tamanho das seções** para exibir no cabeçalho a soma dos tamanhos das pastas favoritas, incluindo seus arquivos em subpastas. O total aparece também com a seção recolhida. Se alguma pasta da seção estiver indisponível, o app informa que o tamanho total está indisponível.
- Ligue **Mostrar arquivos por seção** para somar os arquivos das pastas favoritas, incluindo os de subpastas. A contagem aparece no cabeçalho mesmo com a seção recolhida e pode ser exibida junto com o tamanho. Se alguma pasta não puder ser listada, o cabeçalho mostra **Contagem indisponível**.
- Ligue **Mostrar subpastas por seção** para somar as subpastas em todos os níveis das pastas favoritas, incluindo as vazias. O total aparece no cabeçalho mesmo com a seção recolhida. Se alguma pasta não puder ser listada, o cabeçalho mostra **Contagem de subpastas indisponível**.
- Ligue **Mostrar modificação mais recente por seção** para exibir a data mais recente informada pelo armazenamento para as próprias pastas favoritas. A data fica no cabeçalho mesmo com a seção recolhida. Se nenhuma pasta da seção tiver uma data disponível, o cabeçalho mostra **Data de modificação indisponível**.
- Ligue **Mostrar modificação mais antiga por seção** para exibir a menor data de última modificação disponível entre as próprias pastas favoritas da seção. A data pode aparecer junto com a mais recente e fica visível mesmo com a seção recolhida.
- Ligue **Mostrar criação mais recente por seção** para exibir a maior data de criação registrada pelo PietroFiles entre as pastas favoritas da seção, mesmo quando ela estiver recolhida. O PietroFiles registra essa data para pastas criadas pelo próprio app. Se nenhuma pasta da seção tiver um registro, o cabeçalho mostra **Data de criação indisponível**.
- Em **Favoritos**, toque em **Reorganizar** e pressione um atalho até poder arrastá-lo. Solte-o sobre a posição desejada ou use as setas para subi-lo ou descê-lo. Toque em **Concluir** para voltar à lista. A nova ordem é salva automaticamente.
- Toque no **×** ao lado de um atalho para removê-lo. Os atalhos ficam salvos entre sessões, inclusive quando você escolhe outra pasta autorizada.

### Seleção múltipla

1. Pressione e segure um arquivo ou escolha **Selecionar arquivos** no menu de três pontos. Toque em outros arquivos para marcá-los. No menu de um arquivo com extensão, **Selecionar mesma extensão** marca os arquivos da pasta com a mesma extensão final, inclusive os ocultados pela busca. Por exemplo, `.TXT` e `.txt` são equivalentes. No mesmo menu, **Selecionar arquivos com extensão** seleciona os arquivos que têm qualquer extensão na pasta atual, inclusive os ocultos pela busca. No menu de um arquivo sem extensão, **Selecionar arquivos sem extensão** marca os arquivos sem extensão da pasta atual, incluindo os ocultos pela busca. Nomes como `README` e `.gitignore` entram nessa seleção. Durante a seleção múltipla, pressione e segure um arquivo sem extensão e use **Desmarcar arquivos sem extensão** para desmarcar esse grupo ou **Inverter arquivos sem extensão** para alternar sua seleção na pasta atual, inclusive entre os arquivos ocultos pela busca. Durante a seleção múltipla, pressione e segure um arquivo e toque em **Desmarcar mesma extensão** ou **Inverter mesma extensão**. A inversão desmarca os selecionados e marca os demais arquivos com a mesma extensão. Essas ações abrangem a pasta atual, incluindo os arquivos ocultos pela busca, e preservam a seleção das outras extensões.
2. Use **Selecionar todos** para marcar os arquivos da pasta ou **Inverter seleção** para desmarcar os selecionados e marcar os demais. As duas ações incluem arquivos ocultados pela busca e deixam as subpastas de fora. **Desmarcar todos** limpa a seleção e mantém a busca atual.
3. Com uma busca ativa, toque em **Selecionar resultados** para substituir a seleção pelos arquivos que correspondem à busca. Use **Desmarcar resultados** para desmarcar os arquivos exibidos ou **Inverter resultados** para desmarcar os exibidos que estão selecionados e marcar os demais resultados. As duas ações preservam a seleção dos arquivos ocultados pela busca. No menu de um resultado com extensão, **Selecionar resultados da mesma extensão** substitui a seleção pelos arquivos exibidos que têm a extensão do arquivo escolhido. No menu de um resultado sem extensão, **Selecionar resultados sem extensão** substitui a seleção pelos arquivos sem extensão que aparecem na busca. Durante a seleção múltipla, pressione e segure um resultado e use **Desmarcar resultados da mesma extensão** para desmarcar os arquivos exibidos com aquela extensão. Em um resultado sem extensão, **Desmarcar resultados sem extensão** desmarca somente os arquivos sem extensão que aparecem na busca. Use **Inverter resultados da mesma extensão** ou **Inverter resultados sem extensão** para alternar a seleção do grupo correspondente. Arquivos ocultos pela busca e arquivos fora do grupo escolhido mantêm sua seleção.
4. Toque em **Copiar** ou **Mover**, navegue até o destino e finalize com **Colar** ou **Mover aqui**. Para excluir os arquivos selecionados, toque em **Excluir** e confirme.
5. Se algum arquivo não puder ser processado, o app mostra quantos foram concluídos e indica quais tiveram problemas.

As operações disponíveis dependem das permissões oferecidas pelo Android e pelo provedor da pasta. É possível criar, renomear e excluir pastas quando o provedor permite. A cópia e a movimentação estão disponíveis para arquivos, inclusive em lote.

## Abrir o código no Android Studio

Descompacte o ZIP e abra a pasta `PietroFiles` no Android Studio. O projeto usa Java 17, Android SDK 35 e o Gradle Wrapper. Selecione um dispositivo ou emulador e clique em **Run**.

Com as mesmas ferramentas configuradas, também é possível compilar no terminal:

```sh
./gradlew assembleDebug
```

O APK gerado pelo Gradle fica em `app/build/outputs/apk/debug/app-debug.apk`.
