package com.qingyu.inputmethod.util

object T9PinYinUtils {
    private const val KEYS = "AAADDDGGGJJJMMMPPPPTTTWWWW"

    fun pinyin2T9Key(pinyin: Char): Char =
        if (pinyin in 'a'..'z') KEYS[pinyin - 'a'] else pinyin

    internal fun encode(sound: String): String = buildString(sound.length) {
        for (letter in sound) append(pinyin2T9Key(letter))
    }

    // 同码音节的相对次序即侧栏次序。键码由上面的键位推得，不再维护第二份映射。
    private const val SYLLABLES = """
        a b c e d f g h i j k l o m n p q r s t u v w x y z ba ca ce ai bi ci ch an ao bo bu cu da fa
        de di ei en fo er du fu ga ha ge he gu hu ka la ke le ji li lo ju ku lu lv ma na me ne mi ni
        mo mu nu nv ou pa sa re se pi qi ri si sh po pu qu ru su ta te ti tu wa ya za ye ze xi yi zi
        wo yo wu xu yu zu bai cai ban bao can cao bei ben cen cha bie che chi bin chu ang cou cui cun
        cuo dai dan dao fan dei fei den fen dia die diu eng dou fou dui dun duo gai hai gan gao han
        hao gei hei gen hen gou hou gua hua gui hui gun guo hun huo kai lai kan kao lan lao kei lei
        ken jia lia jie lie jin lin jiu liu kou lou kua jue lve kui jun kun kuo lun luo mai nai man
        mao nan nao mei nei men nen mie nie min nin miu niu mou nou nve nuo pai sai pan pao ran rao
        san sao pei pen ren sen qia sha pie qie she shi pin qin qiu shu pou rou sou que rui sui qun
        run ruo sun suo tai tan tao tei tie tou tui tun tuo wai zai wan yan yao zan zao wei zei wen
        zen xia zha xie zhe zhi xin yin xiu zhu you zou xue yue zui xun yun zun zuo bang cang beng
        ceng chai bian biao chan chao chen bing chou chua chui chun chuo cong cuan dang fang deng feng
        dian diao fiao ding dong duan gang hang geng heng gong hong guai huai guan huan kang lang keng
        leng jian jiao lian liao jing ling kong long kuai juan kuan luan mang nang meng neng mian miao
        nian niao ming ning nong nuan pang rang sang peng reng seng shai pian piao qian qiao shan shao
        shei shen ping qing shou shua shui shun shuo rong song quan ruan suan tang teng tian tiao ting
        tong tuan wang yang zang weng zeng zhai xian xiao zhan zhao zhei zhen xing ying zhou zhua zhui
        zhun zhuo yong zong xuan yuan zuan chang biang cheng chong chuai chuan guang huang jiang liang
        jiong kuang niang qiang shang sheng qiong shuai shuan xiang zhang zheng xiong zhong zhuai
        zhuan chuang shuang zhuang
    """

    internal val table by lazy {
        PinyinTable(SYLLABLES.trim().split(Regex("""\s+""")).groupBy(::encode))
    }

    fun t9KeyToPinyin(t9Sequence: String?): Array<String> = table.prefixes(t9Sequence).labels()

    fun pinyin2Key(sequence: String?): String = table.canonicalCode(sequence)

    fun getT9Composition(composition: String, comment: String): String {
        if (comment.isEmpty()) return composition
        val asciiBuilder = StringBuilder()
        val nonAsciiBuilder = StringBuilder()
        for (ch in composition) if (ch.code <= 0xFF) asciiBuilder.append(ch) else nonAsciiBuilder.append(ch)
        val compositionList = asciiBuilder.split("'")
        val commentParts = comment.split("'").filter { it.isNotEmpty() }
        return if(commentParts.size == compositionList.size) {
            buildString {
                append(nonAsciiBuilder)
                commentParts.zip(compositionList).forEach { (pinyin, compo) ->
                    append(pinyin.take(compo.length))
                    append("'")
                }
            }
        } else composition.lowercase()
    }
}