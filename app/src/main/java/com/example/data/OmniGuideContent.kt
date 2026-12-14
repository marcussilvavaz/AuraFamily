package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * Categorias principais da Central "Como Usar o Omni".
 */
enum class OmniGuideCategory(
    val id: String,
    val label: String,
    val emoji: String
) {
    ALL("ALL", "Tudo", "✨"),
    HUB("HUB", "Hub & Início", "🏠"),
    AGENDA_VOICE("AGENDA_VOICE", "Agenda & Voz", "🎙️"),
    FINANCES("FINANCES", "Finanças & Invest.", "💳"),
    HEALTH("HEALTH", "Saúde & Vacinas", "🩺"),
    MURAL_SHOPPING("MURAL_SHOPPING", "Mural & Compras", "🛒"),
    DIARY("DIARY", "Diário Privado", "📔"),
    SYSTEM("SYSTEM", "IA, Cores & Backup", "⚙️");

    companion object {
        fun fromId(id: String?): OmniGuideCategory {
            return entries.firstOrNull { it.id == id } ?: ALL
        }
    }
}

/**
 * Destinos diretos acionados pelo botão "Abrir agora →" em cada card do Guia.
 */
enum class OmniGuideDestination {
    HUB,
    AGENDA,
    VOICE_COMMAND,
    FINANCES_SUMMARY,
    FINANCES_BANKS,
    FINANCES_GOALS,
    FINANCES_INVESTMENTS,
    HEALTH_ROUTINE,
    HEALTH_DOCUMENTS,
    HEALTH_CONSULTATIONS_VACCINES,
    MURAL_SHOPPING,
    DIARY,
    PROFILE_GEMINI_KEY,
    PROFILE_COLOR_STUDIO,
    PROFILE_BACKUP,
    OPEN_AI_STUDIO_WEB
}

/**
 * Chaves de módulos opcionais usadas para adaptar automaticamente o Guia ao perfil do membro.
 */
object OmniGuideOptionalFlag {
    const val PREGNANCY = "PREGNANCY"
    const val DIABETES = "DIABETES"
    const val BLOOD_PRESSURE = "BLOOD_PRESSURE"
    const val PAIN_FATIGUE = "PAIN_FATIGUE"
    const val INVESTMENTS = "INVESTMENTS"
}

@Immutable
data class OmniGuideTopic(
    val id: String,
    val category: OmniGuideCategory,
    val emoji: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val quickTip: String,
    val keywords: List<String>,
    val actionLabel: String = "Abrir agora →",
    val destination: OmniGuideDestination,
    val requiredModuleFlag: String? = null,
    val isFeaturedAiKeyGuide: Boolean = false
)

/**
 * Dicas rápidas exibidas apenas na primeira visita a cada módulo (100% local).
 */
enum class OmniFirstVisitTipId(
    val key: String,
    val title: String,
    val message: String,
    val targetGuideCategory: OmniGuideCategory
) {
    HUB(
        key = "hub",
        title = "💡 Bem-vindo ao seu Hub!",
        message = "Use as pílulas no topo para ir a Compras, abrir a pílula Recado (0) numa telinha rápida ou somar Água; o card de Finanças no Hub é opcional (ative/oculte em Perfil → Módulos & Meu Hub) e o ícone discreto de caderno no topo abre seu Diário.",
        targetGuideCategory = OmniGuideCategory.HUB
    ),
    FINANCES(
        key = "finances",
        title = "💳 Dica rápida de Finanças",
        message = "Toque em qualquer lançamento do Extrato ou Conta Fixa para revelar Copiar Código de Barras, Copiar Pix e ações rápidas; toque em um banco em 'Contas' para abrir a página dele e use '⋯' no topo para Analisar Mês com IA, exportar ou ler Pix/Extrato.",
        targetGuideCategory = OmniGuideCategory.FINANCES
    ),
    HEALTH_DOCS(
        key = "health_docs",
        title = "🩺 Saúde & Documentos IA",
        message = "Cada pessoa ativa seus próprios módulos de saúde. Use o menu '⋯' no topo para gerar PDF Médico ou gerenciar alarmes de insulina, e escaneie exames em Documentos.",
        targetGuideCategory = OmniGuideCategory.HEALTH
    ),
    MURAL_SHOPPING(
        key = "mural_shopping",
        title = "🛒 Compras & Casa (sem PIN!)",
        message = "A aba Compras abre direto na Lista de Compras sem pedir PIN. Se você tentar adicionar um item que já está na lista (pendente ou marcado no carrinho), o Omni avisa antes de duplicar.",
        targetGuideCategory = OmniGuideCategory.MURAL_SHOPPING
    ),
    VOICE_COMMAND(
        key = "voice_command",
        title = "🎙️ Assistente Universal Omni",
        message = "Pergunte sobre seus dados ('Quanto gastei hoje?', 'O que tem na agenda?') ou dê comandos de ação ('Gastei 30 na padaria e coloca leite na lista'). Você também pode ouvir a resposta em voz alta!",
        targetGuideCategory = OmniGuideCategory.AGENDA_VOICE
    )
}

/**
 * Persistência 100% local (SharedPreferences) para controle de dicas de primeira visita.
 */
object OmniGuidePrefs {
    private const val PREFS_NAME = "omni_local_guide_tips_prefs"
    private const val PREFIX_SEEN_TIP = "seen_first_visit_tip_"

    fun hasSeenTip(context: Context, tipId: OmniFirstVisitTipId): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("$PREFIX_SEEN_TIP${tipId.key}", false)
    }

    fun markTipSeen(context: Context, tipId: OmniFirstVisitTipId) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("$PREFIX_SEEN_TIP${tipId.key}", true).apply()
    }

    fun resetAllFirstVisitTips(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        OmniFirstVisitTipId.entries.forEach { tip ->
            editor.remove("$PREFIX_SEEN_TIP${tip.key}")
        }
        editor.apply()
    }
}

/**
 * Utilitário 100% local e seguro para compartilhar o link oficial do Omni
 * reutilizando exatamente os constantes configurados no AppUpdateManager.kt.
 * NUNCA inclui código de família, e-mail, dados pessoais ou chave API.
 */
object OmniShareHelper {
    const val AI_STUDIO_API_KEY_URL = "https://aistudio.google.com/apikey"

    val officialApkDownloadUrl: String
        get() = AppReleaseMetadata.GITHUB_DEFAULT_APK_DOWNLOAD_URL

    val officialReleasesPageUrl: String
        get() = AppReleaseMetadata.GITHUB_RELEASES_LATEST_PAGE_URL

    fun buildSafeWhatsAppShareText(): String {
        return buildString {
            append("✨ Conheça o Omni — nosso app completo de Família, Agenda, Finanças, Saúde e Listas!\n\n")
            append("📲 Baixar o APK oficial sempre atualizado (Android):\n")
            append(officialApkDownloadUrl)
            append("\n\n🌐 Página de lançamentos:\n")
            append(officialReleasesPageUrl)
            append("\n\n💡 Nota rápida: se o Android pedir, basta permitir a instalação de apps desconhecidos para este arquivo.")
        }
    }

    fun shareOmniApp(context: Context): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Omni — Baixe a versão oficial para Android")
                putExtra(Intent.EXTRA_TEXT, buildSafeWhatsAppShareText())
            }
            val chooser = Intent.createChooser(sendIntent, "Compartilhar o Omni").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyDownloadLink(context: Context): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val clip = ClipData.newPlainText("Link oficial do Omni", officialApkDownloadUrl)
            clipboard.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    fun openGoogleAiStudioApiKeyPage(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_API_KEY_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

/**
 * Conteúdo centralizado e modular da Central "Como Usar o Omni".
 * Fácil de expandir a cada atualização sem alterar a lógica da tela.
 */
object OmniGuideCatalog {

    val featuredAiGuideTopic = OmniGuideTopic(
        id = "guide_ai_gemini_free",
        category = OmniGuideCategory.SYSTEM,
        emoji = "🤖",
        title = "Como ativar a IA gratuita (Chave API Gemini)",
        summary = "Libere leitura de documentos médicos, PDF/extrato bancário, extração dupla de Código de Barras + Pix em faturas, busca de endereços no Google Maps, análise mensal de finanças, refinamento de voz e Carta de Apoio — 100% gratuito com roteamento automático (Neon para análises densas e Hydrogen para tarefas rápidas).",
        steps = listOf(
            "1. Toque no botão 'Abrir Google AI Studio' abaixo e entre com sua conta Google.",
            "2. Toque em 'Create API Key' (Criar chave de API) e selecione um projeto gratuito.",
            "3. Copie o código gerado (começa com 'AIza...') e volte para o Omni.",
            "4. Abra Perfil → Chave API Gemini (IA) em 1 toque, cole a chave e salve para sincronizar com a família."
        ),
        quickTip = "A IA nunca roda em segundo plano e conta com cascata automática de modelos para funcionar mesmo em horários de pico.",
        keywords = listOf("ia", "gemini", "chave", "api", "gratuita", "ai studio", "aistudio", "leitor", "extrato", "cupom", "neon", "hydrogen", "maps"),
        actionLabel = "Ir para Chave API no Perfil",
        destination = OmniGuideDestination.PROFILE_GEMINI_KEY,
        isFeaturedAiKeyGuide = true
    )

    val allTopics: List<OmniGuideTopic> = listOf(
        // 1) PRIMEIROS PASSOS & HUB
        OmniGuideTopic(
            id = "guide_hub_basics",
            category = OmniGuideCategory.HUB,
            emoji = "🏠",
            title = "Primeiros Passos, Blocos do Hub & Pílula Recado (0)",
            summary = "Mostra o essencial de hoje na ordem que você escolher (com sincronização em nuvem): pílula Recado (0) com edição, lembrete e Desfazer, resumo financeiro opcional, Agenda e Saúde.",
            steps = listOf(
                "Toque na pílula 'Recado (0)' para abrir a telinha rápida no próprio Hub: adicione recados com data/hora de lembrete opcional, edite recados na hora e desfaça exclusões ou conclusões com 1 toque.",
                "Personalize quais blocos aparecem e em qual ordem em Perfil → Módulos & Meu Hub (incluindo exibir ou ocultar o Resumo de Finanças no Hub, mantendo a aba Finanças intacta) — suas preferências sincronizam na nuvem.",
                "Use o ícone discreto de caderno no topo para abrir seu Diário Privado dedicado (com botão Voltar), 'Dia Corrido' para foco imediato, '+' para criar itens e o Microfone para o Assistente Universal."
            ),
            quickTip = "A ordem e a visibilidade dos Blocos do Hub são salvas no seu perfil e acompanhadas na nuvem automaticamente.",
            keywords = listOf("hub", "inicio", "blocos", "ordem", "pilulas", "recado", "recados", "editar", "desfazer", "financas opcional", "caderno", "diario", "dia corrido", "foco", "criar", "mais", "microfone", "mapa"),
            destination = OmniGuideDestination.HUB
        ),

        // 2) AGENDA & ASSISTENTE UNIVERSAL POR VOZ
        OmniGuideTopic(
            id = "guide_voice_commands",
            category = OmniGuideCategory.AGENDA_VOICE,
            emoji = "🎙️",
            title = "Assistente Universal Omni (Perguntas, Contexto & Saúde)",
            summary = "Entende perguntas sobre Finanças, Agenda, Compras, Contas a Vencer, Recados e Saúde, mantém memória curta para perguntas de continuação e executa ações simples ou múltiplas.",
            steps = listOf(
                "Perguntas com continuação: pergunte 'Quanto gastei este mês?' e depois continue com 'E só em alimentação?' ou 'O que tem hoje?' seguido de 'E amanhã?'. Toque em 'Nova conversa' para limpar o contexto.",
                "Consulte também sua Saúde ('Qual minha última glicemia?', 'Como está minha pressão?', 'Quanta água bebi hoje?', 'Quantas vacinas faltam?') e contas a vencer, com leitura em voz alta (TTS).",
                "Ações simples ou múltiplas ('Gastei 35 na farmácia e coloca dipirona na lista') e atalho 'Lista de compras': separa cada item, avisa de duplicados e oferece Desfazer rápido. O Assistente nunca acessa seu Diário Privado."
            ),
            quickTip = "Fale com calma: o microfone tolera pausas naturais sem cortar a frase no meio e mantém o texto capturado.",
            keywords = listOf("voz", "microfone", "assistente", "comando", "pergunta", "contexto", "continuacao", "glicemia", "pressao", "agua", "vacinas", "saude", "ouvir", "tts", "falar", "refinar", "ia", "desfazer", "lista de compras", "despesa", "gastei", "agenda", "alarme"),
            actionLabel = "Abrir Assistente agora →",
            destination = OmniGuideDestination.VOICE_COMMAND
        ),
        OmniGuideTopic(
            id = "guide_agenda_alarms",
            category = OmniGuideCategory.AGENDA_VOICE,
            emoji = "📅",
            title = "Agenda Familiar, Busca no Google Maps & Alarmes Exatos",
            summary = "Controla compromissos com busca inteligente de endereços no Google Maps (contextualizada na sua cidade) e alarmes exatos mesmo com tela bloqueada.",
            steps = listOf(
                "Ao preencher o campo Local na Agenda, em Exames/Consultas ou em Vacinas do Bebê, toque em 'Buscar local (Maps)' para ver sugestões reais de endereço na sua cidade.",
                "Ative o alarme ao criar a tarefa; se o Android pedir, autorize 'Alarmes Exatos' no aviso discreto.",
                "Para tarefas sem hora marcada, use a Caixa de Entrada da Agenda e puxe para o dia quando quiser."
            ),
            quickTip = "Quando uma tarefa tem 'Gerar despesa ao concluir' ativo, marcar como feita já lança o gasto automaticamente em Finanças.",
            keywords = listOf("agenda", "tarefa", "alarme", "maps", "local", "endereco", "notificacao", "soneca", "calendario", "compromisso"),
            destination = OmniGuideDestination.AGENDA
        ),

        // 3) FINANÇAS, BANCOS, EMPRÉSTIMOS & INVESTIMENTOS
        OmniGuideTopic(
            id = "guide_finances_banks",
            category = OmniGuideCategory.FINANCES,
            emoji = "🏦",
            title = "Contas Individuais vs. Familiares, Bancos & Faturas",
            summary = "Contas marcadas como Individuais mantêm todas as despesas, receitas, faturas e saldos 100% privados e isolados dos totais da Família.",
            steps = listOf(
                "Ao criar ou mudar uma conta/cartão para Individual (🔒), todos os lançamentos dela — existentes e futuros — passam automaticamente a Individual.",
                "Use os filtros Tudo, Familiar e Individual em Finanças e no Hub para ver totais, projeções e exportações perfeitamente isolados por escopo.",
                "Na aba 'Contas', toque em qualquer banco para abrir a página exclusiva dele; use '-' / '+/-' no saldo se a conta estiver negativa."
            ),
            quickTip = "A Renda Base fica em 'Metas & Fixas' exclusivamente para o Plano 60/20/20, sem inflar seu Saldo Total em Contas.",
            keywords = listOf("financas", "banco", "conta", "individual", "familiar", "privado", "cartao", "fatura", "credito", "parcela", "negativo", "renda base", "60/20/20", "transferencia", "extrato"),
            destination = OmniGuideDestination.FINANCES_SUMMARY
        ),
        OmniGuideTopic(
            id = "guide_finances_pix_extract_loans",
            category = OmniGuideCategory.FINANCES,
            emoji = "🧾",
            title = "Compartilhar → Omni, Código de Barras + Pix em 1 Toque & Análise IA",
            summary = "Compartilhe qualquer boleto, fatura ou comprovante direto do banco/WhatsApp para o Omni salvar automaticamente e copie Código de Barras ou Pix tocando no lançamento.",
            steps = listOf(
                "Abra a fatura, boleto ou comprovante no app do seu banco, WhatsApp ou e-mail, toque em 'Compartilhar' do Android e escolha o Omni: ele extrai e salva automaticamente em Finanças.",
                "No Extrato do Mês (aba Resumo) ou em Contas Fixas (aba Metas & Fixas), toque em qualquer conta ou lançamento compacto para revelar os botões 'Copiar Código de Barras' e 'Copiar Pix' em 1 toque.",
                "No menu '⋯' no topo de Finanças, toque em 'Analisar Mês com IA ✨' para ver insights sobre gastos, fatura aberta e regra 60/20/20, e gerencie Empréstimos em 'Metas & Fixas'."
            ),
            quickTip = "Se faltar o valor na imagem ou se o boleto já tiver sido salvo antes, o Omni abre a tela pré-preenchida para você revisar com segurança sem duplicar.",
            keywords = listOf("compartilhar", "share", "automatico", "pix", "qrcode", "codigo de barras", "linha digitavel", "boleto", "extrato", "pdf", "analisar mes", "emprestimo", "financiamento", "parcela", "juros", "metas", "fixas"),
            destination = OmniGuideDestination.FINANCES_SUMMARY
        ),
        OmniGuideTopic(
            id = "guide_finances_investments",
            category = OmniGuideCategory.FINANCES,
            emoji = "📈",
            title = "Carteira de Investimentos, Proventos & Bola de Neve",
            summary = "Acompanhe Ações, FIIs, Renda Fixa e Cripto separados do seu Saldo em Contas, com PM, ROI, DY/YoC e simulador.",
            steps = listOf(
                "Use o card da Conta Corretora para aportes e proventos sem alterar seu 'Saldo Total em Contas' do mês.",
                "Cadastre ativos para acompanhar Preço Médio (PM com taxas), ROI de preço, ROI total e cotações B3 gratuitas.",
                "Na Agenda & Proventos, busque avisos anunciados sob demanda com IA e simule o efeito Bola de Neve."
            ),
            quickTip = "Você pode definir metas percentuais por classe (ex.: 40% FIIs, 40% Ações, 20% Renda Fixa) para balancear seus próximos aportes.",
            keywords = listOf("investimentos", "acoes", "fiis", "renda fixa", "cripto", "corretora", "dividendos", "proventos", "bola de neve", "roi", "dy", "patrimonio"),
            destination = OmniGuideDestination.FINANCES_INVESTMENTS,
            requiredModuleFlag = OmniGuideOptionalFlag.INVESTMENTS
        ),

        // 4) SAÚDE, DOCUMENTOS IA & VACINAS
        OmniGuideTopic(
            id = "guide_health_modules_pdf",
            category = OmniGuideCategory.HEALTH,
            emoji = "🩺",
            title = "Saúde por Pessoa, Trackers & PDF Médico",
            summary = "Cada integrante ativa apenas seus módulos e acessa PDF Médico, alarmes de insulina e histórico pelo menu '⋯' no topo.",
            steps = listOf(
                "Em famílias com mais de uma pessoa, selecione o integrante no topo de Saúde para ver dados isolados daquela pessoa.",
                "Crie seus trackers diários em 'Inegociáveis do Dia' (água, vitaminas, caminhada, etc.).",
                "Toque no menu '⋯' no topo de Saúde para Gerar / Compartilhar PDF Médico, ajustar Doses de Insulina ou repor insumos."
            ),
            quickTip = "As configurações de saúde (Gestação, Glicemia, Pressão, Dia Difícil) são independentes no celular de cada pessoa.",
            keywords = listOf("saude", "pdf", "medico", "whatsapp", "relatorio", "tracker", "inegociaveis", "pessoa", "menu"),
            destination = OmniGuideDestination.HEALTH_ROUTINE
        ),
        OmniGuideTopic(
            id = "guide_health_documents_scanner",
            category = OmniGuideCategory.HEALTH,
            emoji = "📄",
            title = "Documentos Médicos IA (Múltiplas Folhas & PDF)",
            summary = "Digitalize pedidos de exames, receitas ou laudos com várias páginas e agende exames na Agenda com 1 toque.",
            steps = listOf(
                "Em Saúde → 'Documentos', toque em '+ Digitalizar / Importar' e anexe várias fotos ou um PDF.",
                "A IA extrai nome do exame, preparo (ex.: jejum), médico e data sugerida automaticamente.",
                "Toque em 'Agendar na Agenda' no pedido extraído para criar o compromisso com alarme e link direto."
            ),
            quickTip = "O resumo salvo em nuvem usa apenas texto e metadados leves — 100% compatível com o plano gratuito sem Firebase Storage.",
            keywords = listOf("documentos", "exame", "receita", "laudo", "scanner", "pdf", "folhas", "paginas", "ia"),
            actionLabel = "Abrir Documentos →",
            destination = OmniGuideDestination.HEALTH_DOCUMENTS
        ),
        OmniGuideTopic(
            id = "guide_health_baby_vaccines",
            category = OmniGuideCategory.HEALTH,
            emoji = "💉",
            title = "Calendário de Vacinas do Bebê & Consultas",
            summary = "Planeja 'O que tomar e Quando tomar' (SUS/PNI e Particulares) com datas calculadas pelo nascimento ou DPP.",
            steps = listOf(
                "Em Saúde → 'Consultas & Vacinas', confira a data de nascimento ou DPP do bebê.",
                "Toque em 'Gerar Calendário com IA' para montar as doses recomendadas do PNI e da rede particular.",
                "Marque doses como 'Tomada', adicione vacinas extras ou toque em 'Agendar na Agenda' para criar alarme."
            ),
            quickTip = "Na mesma aba ficam suas 'Dúvidas e Sintomas para o Médico', onde você marca o que já foi respondido na consulta.",
            keywords = listOf("vacinas", "vacina", "bebe", "calendario", "pni", "sus", "consulta", "duvidas", "pediatra"),
            actionLabel = "Abrir Vacinas →",
            destination = OmniGuideDestination.HEALTH_CONSULTATIONS_VACCINES
        ),
        OmniGuideTopic(
            id = "guide_health_pregnancy",
            category = OmniGuideCategory.HEALTH,
            emoji = "🤰",
            title = "Acompanhamento de Gestação & Evolução do Bebê",
            summary = "Mostra semanas gestacionais, trimestre, tamanho comparativo do bebê e checklist pré-natal sincronizado com o casal.",
            steps = listOf(
                "Informe a DPP (Data Prevista do Parto), o nome e o sexo do bebê no Onboarding ou em Perfil → Módulos.",
                "Alterne o comparador visual entre Doce, Fruta ou Animal e abra o Checklist Pré-Natal no cartão.",
                "Use o atalho '💉 Vacinas do Bebê →' direto do cartão para planejar a caderneta."
            ),
            quickTip = "Mesmo que só um dos pais ative o card no celular, a DPP e o nome do bebê ficam sincronizados na família.",
            keywords = listOf("gestacao", "gravidez", "dpp", "bebe", "prenatal", "semanas", "trimestre"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.PREGNANCY
        ),
        OmniGuideTopic(
            id = "guide_health_diabetes",
            category = OmniGuideCategory.HEALTH,
            emoji = "🩸",
            title = "Glicemia, Insulina & Cronômetro Pós-Refeição",
            summary = "Registra medições em 6 períodos, doses de insulina e dispara alarme exato de 1 hora após a refeição.",
            steps = listOf(
                "No Hub ou em Saúde, escolha a refeição no Cronômetro Pós-Refeição de 1h para receber notificação na hora certa.",
                "Toque na notificação para abrir o registro de glicemia já no período correspondente.",
                "Registre doses de insulina rápida/basal e acompanhe tudo no PDF Médico."
            ),
            quickTip = "Você pode personalizar quais períodos de glicemia usa (Jejum, Pós-Café, Pré/Pós-Almoço, Pré/Pós-Janta) em Perfil → Módulos.",
            keywords = listOf("glicemia", "diabetes", "insulina", "cronometro", "refeicao", "jejum"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.DIABETES
        ),
        OmniGuideTopic(
            id = "guide_health_bp",
            category = OmniGuideCategory.HEALTH,
            emoji = "❤️",
            title = "Pressão Arterial & Lembrete Diário",
            summary = "Acompanha sistólica, diastólica e pulso com histórico limpo e lembrete fixo configurável.",
            steps = listOf(
                "Registre sua aferição com pressão máxima, mínima e batimentos na aba Saúde.",
                "Configure seu horário diário preferido em Perfil → Módulos de Saúde.",
                "Todas as aferições entram automaticamente no Relatório PDF para levar ao cardiologista ou obstetra."
            ),
            quickTip = "Edite ou exclua qualquer medição tocando nos ícones do histórico diário.",
            keywords = listOf("pressao", "arterial", "batimentos", "pulso", "lembrete"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.BLOOD_PRESSURE
        ),
        OmniGuideTopic(
            id = "guide_health_pain_fatigue",
            category = OmniGuideCategory.HEALTH,
            emoji = "🫶",
            title = "Modo Dia Difícil / Dor & Fadiga",
            summary = "Acolhe dias de cansaço ou dor intensa priorizando apenas suas tarefas essenciais na Agenda.",
            steps = listOf(
                "Ative o Modo Dia Difícil no banner da Agenda ou ao registrar sua energia do dia.",
                "As tarefas não essenciais são suavizadas para reduzir sobrecarga mental.",
                "Desative com 1 toque assim que estiver se sentindo melhor."
            ),
            quickTip = "Marque como 'Essencial' apenas o que realmente não pode esperar ao criar suas tarefas.",
            keywords = listOf("dia dificil", "dor", "fadiga", "cansaco", "essencial", "energia"),
            destination = OmniGuideDestination.AGENDA,
            requiredModuleFlag = OmniGuideOptionalFlag.PAIN_FATIGUE
        ),

        // 5) COMPRAS & CASA (LISTA DE COMPRAS + RECADOS)
        OmniGuideTopic(
            id = "guide_mural_shopping",
            category = OmniGuideCategory.MURAL_SHOPPING,
            emoji = "🛒",
            title = "Lista de Compras Limpa (Sem PIN + Alerta de Repetido)",
            summary = "A aba Compras abre direto na Lista de Compras com visual limpo (sem sub-abas empilhadas e sem pedir PIN), avisa se um produto já está na lista e facilita cotações e cupons.",
            steps = listOf(
                "Toque em Compras na barra inferior para ver sua Lista de Compras imediatamente, sem barras extras no topo e sem passar pelo bloqueio do Diário.",
                "Ao adicionar um item manualmente ou pelo atalho 'Lista de compras' do Microfone, o Omni compara nomes (ignorando acentos e maiúsculas) e avisa se já existe pendente ou no carrinho.",
                "Use 'Cotar IA' e 'Cupom' no topo para estimar ou importar notas fiscais; os Recados da casa ficam sempre à mão na pílula 'Recado (0)' no Hub."
            ),
            quickTip = "O menu '+' no topo tem grade rápida em 2 colunas para criar Tarefa, Gasto/Receita, Item na Lista, Recado, Nota no Diário ou abrir o Assistente de Voz.",
            keywords = listOf("compras", "casa", "mural", "mercado", "repetido", "duplicado", "carrinho", "corredor", "preco", "cupom", "nota fiscal", "recados", "prioridade"),
            destination = OmniGuideDestination.MURAL_SHOPPING
        ),

        // 6) DIÁRIO PRIVADO
        OmniGuideTopic(
            id = "guide_private_diary",
            category = OmniGuideCategory.DIARY,
            emoji = "📔",
            title = "Diário Privado (Tela Dedicada + PIN Isolado)",
            summary = "Acesse pelo ícone discreto de caderno na barra superior — tela dedicada com botão Voltar, 100% privada (nunca vai para a família nem para o Assistente de Voz) e PIN/Biometria isolado.",
            steps = listOf(
                "Toque no ícone discreto de caderno no topo de qualquer tela (ou escolha 'Nota no Diário' no botão '+'): se o bloqueio estiver ativo, o desbloqueio por PIN/Biometria aparece apenas para o Diário.",
                "Na barra silenciosa do topo do Diário, use a seta Voltar para retornar exatamente à aba anterior, o Mês/Ano para o calendário, a lupa para buscar, o envelope ✉️ para Cartas de Apoio IA ou o cadeado 🔒 para o PIN/Biometria.",
                "Toque em qualquer entrada do seu caderno para abrir o modo leitura limpo, editar ou gerar uma Carta de Apoio sobre aquele dia."
            ),
            quickTip = "O bloqueio por PIN/Biometria protege exclusivamente o Diário Privado, sem interferir no Hub, Agenda, Finanças ou Lista de Compras.",
            keywords = listOf("diario", "privado", "caderno", "icone", "topo", "voltar", "pin", "biometria", "carta", "apoio", "humor", "sintomas", "voz", "calendario", "ia"),
            destination = OmniGuideDestination.DIARY
        ),

        // 7) PERSONALIZAÇÃO, WIDGETS & BACKUP
        OmniGuideTopic(
            id = "guide_colors_widgets_backup",
            category = OmniGuideCategory.SYSTEM,
            emoji = "🎨",
            title = "Perfil Ajustes, Estúdio de Cores, Widgets & Backup",
            summary = "Configurações organizadas em grupos estilo Ajustes: Estúdio de Cores Claro/Escuro/AMOLED, Chave API em 1 toque, 4 widgets e Backup JSON.",
            steps = listOf(
                "Em Perfil → Estúdio de Cores & Tema, personalize fundo, cartões, fonte e cor de cada aba separadamente para Claro, Escuro e AMOLED.",
                "Adicione até 4 widgets do Omni na tela inicial do Android (Resumo Completo, Lista de Compras, Saldo & Finanças e Glicemia/Saúde).",
                "Em Perfil → Backup JSON & Dados, exporte ou restaure tudo offline; toque na barra de Nuvem & Versão no topo do Perfil para conferir atualizações."
            ),
            quickTip = "Cada membro da família mantém seu próprio Estúdio de Cores e tema salvo sem interferir no celular do outro.",
            keywords = listOf("cores", "estudio", "tema", "amoled", "widget", "widgets", "backup", "json", "atualizacao", "ota", "personalizacao", "ajustes"),
            actionLabel = "Abrir Estúdio de Cores →",
            destination = OmniGuideDestination.PROFILE_COLOR_STUDIO
        )
    )

    fun filterTopics(
        query: String,
        selectedCategory: OmniGuideCategory,
        config: AppCustomizationConfig,
        showAllModules: Boolean
    ): Pair<List<OmniGuideTopic>, Int> {
        val all = allTopics + featuredAiGuideTopic
        val hiddenByProfile = all.count { topic ->
            !showAllModules && isTopicHiddenByProfile(topic, config)
        }
        val normalizedQuery = query.trim().lowercase()

        val visible = all.filter { topic ->
            val categoryMatch = selectedCategory == OmniGuideCategory.ALL || topic.category == selectedCategory
            val moduleVisible = showAllModules || normalizedQuery.isNotBlank() || !isTopicHiddenByProfile(topic, config)
            val queryMatch = if (normalizedQuery.isBlank()) {
                true
            } else {
                topic.title.lowercase().contains(normalizedQuery) ||
                    topic.summary.lowercase().contains(normalizedQuery) ||
                    topic.quickTip.lowercase().contains(normalizedQuery) ||
                    topic.category.label.lowercase().contains(normalizedQuery) ||
                    topic.steps.any { it.lowercase().contains(normalizedQuery) } ||
                    topic.keywords.any { it.lowercase().contains(normalizedQuery) }
            }
            categoryMatch && moduleVisible && queryMatch
        }
        return visible to hiddenByProfile
    }

    private fun isTopicHiddenByProfile(
        topic: OmniGuideTopic,
        config: AppCustomizationConfig
    ): Boolean {
        return when (topic.requiredModuleFlag) {
            OmniGuideOptionalFlag.PREGNANCY -> !config.pregnancyEnabled
            OmniGuideOptionalFlag.DIABETES -> !config.diabetesEnabled
            OmniGuideOptionalFlag.BLOOD_PRESSURE -> !config.bloodPressureEnabled
            OmniGuideOptionalFlag.PAIN_FATIGUE -> !config.chronicPainFatigueEnabled
            OmniGuideOptionalFlag.INVESTMENTS -> !config.investmentsEnabled
            else -> false
        }
    }
}
