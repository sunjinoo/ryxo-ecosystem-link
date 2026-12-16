#!/usr/bin/env python3
"""Brazilian Portuguese rows for the keys Arabic carries and pt-BR does not, written from the English source.

The Arabic table is the reference: it is the owner's own language and the one kept complete. A key that exists there
and nowhere else in Brazilian Portuguese is a row the interface will fall back to English for, so each one is translated here in
the same register as the rest of the table - identifiers a person looks up (SPI_SETDESKWALLPAPER, WorkerW, OSHI,
JavaFX, DSX_PYTHON) stay as they are, and "supported" is "compatível" because that is the word this table already
uses for it - its own summary line says "não compatíveis".
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

PORTUGUESE = [
    ' VRAM: a carga não é exposta pelo driver',
    'Um perfil define a velocidade e o tom entregues à voz do sistema. Nada é gravado e nada é enviado.',
    'CHAVE DE API',
    'Adaptador não informado por esta área de trabalho',
    'Todos os skins',
    'Organize os painéis numa tela, alinhe-os a uma grade, reordene as camadas, desfaça e exporte o layout como JSON. Isto edita os layouts de widgets da área de trabalho; não reorganiza as páginas do próprio aplicativo.',
    'INTEGRADO',
    'TEMA INTEGRADO',
    'A escuta em segundo plano é opcional e vem desligada. Com o interruptor ligado, o microfone só é usado para procurar estas frases; o áudio é transcrito nesta máquina e o clipe é apagado na hora.',
    'TEMA PERSONALIZADO',
    'Muda todas as partes da interface.',
    'Muda apenas {0}; todas as outras partes mantêm o tema atual.',
    'Fechar na bandeja: não disponível nesta área de trabalho',
    'Composição aplicada',
    'Composição salva',
    'O histórico da conversa fica na memória só nesta sessão; não é gravado no disco.',
    'Personalizado',
    'Ajuda de design para este aplicativo. As respostas vêm de um endpoint de modelo que você configura com sua própria chave, ou do assistente predefinido incluído nesta cópia; o selo sempre diz qual.',
    'ENDPOINT',
    'Efeitos ativados',
    'Efeitos reduzidos',
    'Todos os elementos',
    'Cada arquivo é conferido contra o checksum do publicador antes de qualquer instalação, e os arquivos ficam guardados cifrados ao lado do aplicativo.',
    'Totalmente compatível',
    'Dê um nome à composição para encontrá-la na sua lista.',
    'Valores de registro em HKCU DWM e Personalize; é preciso reiniciar o Explorer para a barra de tarefas.',
    'NESTA COMPILAÇÃO',
    'INSTALADO',
    'Aplicativo de desktop Java (JavaFX). Não é um binário nativo do Windows; veja a matriz de compatibilidade.',
    'Caminho do Java',
    'Ambiente de execução Java',
    'LaunchAgent',
    'Linux: a integração com o desktop fica limitada ao que o ambiente gráfico expõe',
    'Lisa responde com o modelo de linguagem instalado nesta máquina. O selo acima da conversa sempre nomeia o motor que responde, e o cartão de ações lista o que ela pode fazer dentro do RYXO.',
    'Lisa controla este aplicativo, não o sistema operacional. O RYXO executa estas ações ele mesmo; nenhuma delas é um comando de shell. Na música, Lisa diz ao player de música do desktop o que fazer; esses são os controles do próprio player, não o controle do sistema operacional. Uma ação sensível mostra seus argumentos exatos e espera o seu sim, e uma recusa é informada como recusa.',
    'MODELO',
    'CONEXÃO COM O MODELO',
    'AINDA NÃO EMPACOTADO',
    'NÃO COMPATÍVEL COM ESTA PLATAFORMA',
    'Nome necessário',
    'Nenhum sensor de ventoinha é exposto ao aplicativo nesta máquina.',
    'O sistema operacional não informa nenhum adaptador gráfico. A carga da GPU não está disponível nesta máquina.',
    'Nenhum lugar está definido, então não há clima a mostrar. Defina um nos ajustes.',
    'Nenhum sensor respondeu nesta máquina, então nenhum valor é mostrado em vez de um palpite.',
    'Não detectado',
    'Não exposto por nenhuma API portátil; esta compilação não inventa o valor',
    'Não informado pelo sistema operacional nesta máquina',
    'Nada está tocando. Inicie uma faixa no Spotify ou Música e ela aparece aqui.',
    'Área de notificação: disponível nesta área de trabalho. Fechar na bandeja vale a partir do próximo fechamento da janela.',
    'Área de notificação: não disponível nesta área de trabalho ({0}), então a janela sempre fecha normalmente. No Windows a janela fecha na área de notificação e o menu da bandeja a reabre ou a encerra.',
    'Os painéis são marcadores de layout. Um painel fica ativo quando um widget desse tipo é vinculado a ele na página Área de trabalho.',
    'Parcialmente compatível',
    'Escolha entre os aplicativos em execução. O fechamento é suave e sempre pergunta antes. Processos do sistema, de segurança, de driver, de áudio, de entrada e de acessibilidade são recusados, e o anti-cheat nunca é tocado.',
    'Python não foi encontrado nesta máquina, então o motor não pode iniciar nem com o modelo presente. Instale o Python 3.10 ou mais recente, ou defina DSX_PYTHON.',
    'O RYXO instala pequeno e cresce sob demanda. Cada parte abaixo diz do que é responsável, ',
    'O RYXO instala pequeno e cresce sob demanda. Cada parte abaixo diz do que é responsável, o tamanho, a licença e se está nesta máquina. O que não está instalado continua visível aqui como opção com a forma de obtê-lo, e seus arquivos ficam guardados cifrados ao lado do aplicativo.',
    'Lidas do sistema operacional via OSHI. Tudo o que o sistema não expõe é marcado como indisponível.',
    'Lido do sistema operacional. Tudo o que o sistema não expõe é marcado como indisponível.',
    'Contadores reais amostrados desta máquina a cada {0} s via OSHI',
    'Remover a chave',
    'Reabre aplicativos fechados só se você pedir; tudo o que não consegue restaurar é informado.',
    'Segundo o OSHI',
    'Cantos arredondados, sombra e opacidade da janela são aplicados pelo próprio aplicativo. Desfocar o que está atrás da janela não é possível pelo JavaFX, então o arquivo registra isso como indisponível em vez de fingir.',
    'SIGTERM, com a lista de bloqueio aplicada',
    'Salvar a chave',
    'Mudança de uma parte aplicada',
    'Entrada na pasta de inicialização',
    'Guardada em ai.key com permissões só do proprietário',
    'Compatível',
    'Mudanças de estado do sistema',
    'EDITOR DE TEMAS',
    'BIBLIOTECA DE TEMAS',
    'Testar a conexão',
    'Essa não é uma das ações próprias do RYXO, então nada foi executado. Eu controlo este aplicativo, não o sistema operacional.',
    'Os arquivos vêm dos dois repositórios listados acima, são conferidos contra os checksums do publicador e ficam na pasta de modelos do aplicativo. Nada mais é baixado.',
    'A chave é gravada em ai.key na pasta de dados deste aplicativo, legível só pela sua conta de usuário. Nunca é registrada em log, nunca é mostrada de volta nesta página e nunca é enviada a lugar algum além do endpoint acima. Deixe-a vazia para continuar com o assistente predefinido.',
    'Não há endpoint, nem chave, nem caminho de rede: o arquivo do modelo está nesta máquina e cada resposta é calculada aqui.',
    'Este aplicativo ainda não tem superfície de {0}, então esta mudança não pode ser aplicada aqui.',
    'Este é o tema da área de trabalho em si, não o skin do aplicativo: o fundo, o relógio, os widgets, o dock e o player. O relógio lê a hora do sistema, o calendário datas reais, os medidores o mesmo amostrador do painel, o player a sessão de mídia que esta máquina expõe e o visualizador uma gravação real da saída. Tudo o que o sistema não fornece é mostrado como indisponível.',
    'Esta plataforma não expõe nenhum sensor de temperatura do processador aos programas do usuário.',
    'Indisponível nesta máquina',
    'Não compatível',
    'VRAM não informada: o driver não expõe a carga',
    'VRAM não informada / desconhecida',
    'O QUE O PREDEFINIDO PODE RESPONDER',
    'Só Windows 10; o Windows 11 ignora a maior parte',
    'Interface COM IDesktopWallpaper do Windows 8 ou posterior',
    'O Windows bloqueia a substituição do menu Iniciar por terceiros sem alterar o shell; deliberadamente não tentado',
    'host sem bordas e sempre no topo, opcionalmente vinculado ao WorkerW.',
    'relógio',
    'depende de o firmware expô-lo via WMI',
    'só fechamento suave, com a lista de bloqueio aplicada',
    'instalado mas não em execução',
    'tela de bloqueio',
    'mais threads que processadores: o trabalho vai enfileirar',
    'precisa de um processo de renderização separado',
    'nenhuma fonte de sensores nesta máquina o expõe',
    'não disponível como gatilho; nenhuma regra pode disparar com ele',
    'não disponível nesta plataforma',
    'não implementado: nenhuma regra dispara com ele, e ele é listado aqui em vez de oferecido no editor',
    'um processador',
    'aplicativos abertos',
    'uma parte mudou',
    'várias partes mudaram',
    'somente leitura no Windows 11',
    'requer registrar uma extensão do shell',
    'agendada pelo aplicativo',
    'mostrando {0} de {1} skins correspondentes, {2} na biblioteca',
    'barra de tarefas',
    'a chamada de papel de parede do Windows, SPI_SETDESKWALLPAPER',
    'a chamada de janela em primeiro plano do Windows comparada ao retângulo do monitor',
    'a chamada de atributos de janela do Windows, atributos 20/34/35/36. O Windows não oferece leitura, então restaurar volta ao padrão do sistema.',
    'o limite é maior que o heap que este ambiente vai usar, então nunca chega a valer',
    'esta área de trabalho não expõe nenhuma API pública para isso',
    'desconhecido',
    'não compatível nesta plataforma',
    'usuário',
    'palavra de ativação "{0}" - voz {1} - {2}',
    'moldura da janela',
    'dentro do heap que este ambiente vai usar',
    'dentro dos processadores que esta máquina tem',
    '{0} preferência',
    '{0} preferências',
    '{0} regra',
    '{0} regras',
]


def table(code):
    out = {}
    path = os.path.join(ROOT, "app/resources/i18n/%s.tsv" % code)
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out[key] = value
    return out


def main():
    ar = table("ar")
    pt = table("pt-BR")
    missing = [k for k in ar if k not in pt]
    if len(missing) != len(PORTUGUESE):
        print("the list has %d translations and %d keys are missing" % (len(PORTUGUESE), len(missing)))
        return 1
    path = os.path.join(ROOT, "app/resources/i18n/pt-BR.tsv")
    text = open(path, encoding="utf-8").read()
    if not text.endswith("\n"):
        text += "\n"
    for key, value in zip(missing, PORTUGUESE):
        text += key + "\t" + value + "\n"
    open(path, "w", encoding="utf-8").write(text)
    print("added %d Brazilian Portuguese rows" % len(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
