package com.qingyu.inputmethod.util

object LX17PinYinUtils {
    // 自定义短语首字母的键位与二码音节表独立。
    private const val INITIALS = "HBFDWFGHJJJLMNXHQNMTDXWXYW"
    fun pinyin2Lx17Key(pinyin: Char): String =
        (if (pinyin in 'a'..'z') INITIALS[pinyin - 'a'] else pinyin).toString()

    // 首行是第二键。每行依次为第一键、单键提示、17 个二码格。- 表示无整音节。
    // 两个生成脚本经 tools/ls17_table.py 读取同一张表。
    private const val lx17PinyinMap = """
        HSZBXMLDYWJNCQGFT
        H h,p ha,hua,pa hen,pen,pin hang,pang,piao hao,pao huai,huan,po pie,huo hai,pai hu,pu heng,peng,ping he pi han,pan hui huang,pian hei,pei,hun hiu,hou,pou hong
        S sh shua,sha shen shang shao shuai,shuan shuo shai shu sheng she shi shan shui shuang shun,shei shou -
        Z zh zha,zhua zhen zhang zhao zhuai,zhuan zhuo zhai zhu zheng zhe zhi zhan zhui zhuang zhun zhou zhong
        B b ba ben,bin bang,biao bao bo bie bai bu beng,bing - bi ban biang bian bei - -
        X x xia xin xiao xiong xuan xie xue xu xing - xi xiang xian xun xun xiu -
        M m,s ma,sa men,sen,min mang,sang,miao mao,sao mo,suan mie,muo,suo mai,sai mu,su ming,meng,seng se,me mi,si man,san sui mian mei,sun mou,sou,miu song
        L l la,lia lin lang,liao lao luan,lv,lo lie,luo lai,lve lu leng,ling le li lan liang lian lei,lun liu,lou long
        D d da den dang,diao dao duan die,duo dai du deng,ding de di dan dui duang,dian dun,dei diu,dou dong
        Y y ya yin yang yao yuan - yue yu ying ye yi yan - - yun you yong
        W w,z wa,za wen,zen wang,zang zao zuan,wo zuo zai,wai zu,wu zeng,weng ze zi zan,wan zui - zei,wei,zun zou zong
        J j,k jia,kua,ja,ka ken,jin kang,jiao jiong,kao kuai,juan,kuan jie,kuo kai,jue ku,ju keng,jing ke ji kan jiang,kui kuang,jian jun,kun jiu,kou kong
        N n,r na nen,ren,nin nang,rang,niao nao,rao ruan,nuan,nv nie,ruo,nuo nai,nve ru,nu reng,neng,ning ne,re ni,ri nan,ran niang,rui nian nei,run niu,rou nong,rong
        C ch chua,cha chen chang chao chuai,chuan chuo chai chu cheng che chi chan chui chuang chun chou chong
        Q q qia,a qin,en qiao,ang qiong,ao quan,o qie que,ai qu qing,eng e i an qiang qian qun,ei qiu,ou er
        G g gua,ga gen gang gao guai,guan guo gai gu geng ge - gan gui guang gei,gun gou gong
        F f,c fa,ca fen,cen fang,cang cao cuan,fo fuo,cuo cai fu,cu feng,ceng ce ci fan,can cui - fei,cun fou,cou cong
        T t ta - tang,tiao tao tuan tie,tuo tai tu teng,ting te ti tan tui tian tun,tei tou tong
    """

    internal val table by lazy {
        val rows = lx17PinyinMap.trimIndent().lines()
        val columns = rows.first()
        val entries = buildMap {
            for (row in rows.drop(1)) {
                val cells = row.split(' ')
                val first = cells[0]
                put(first, cells[1].split(','))
                for (i in columns.indices) {
                    val cell = cells[i + 2]
                    if (cell != "-") put(first + columns[i], cell.split(','))
                }
            }
        }
        PinyinTable(entries)
    }

    fun lx17KeyToPinyin(sequence: String?): Array<String> = table.prefixes(sequence).labels()

    fun pinyin2Key(sequence: String?): String = table.canonicalCode(sequence)
}
