package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Two separate legal documents, shown as two separate full pages. */
public class LegalActivity extends Activity {

    public static final String TERMS = "terms";
    public static final String PRIVACY = "privacy";

    private static final String[][] TERMS_SECTIONS = {
            {"一、协议的订立", "本协议是你与本应用开发者之间关于使用「风筝」（下称“本应用”）的约定。你在启动页点击“同意”即表示已完整阅读、理解并接受本协议全部条款；如不同意，请点击“不同意并退出”，本应用将立即关闭且不收集任何信息。"},
            {"二、服务性质", "本应用是一款角色扮演对话工具。对话中的角色并非真人，其性格、经历与语气由你自行设定；所有回复均在你发送消息后，由第三方大语言模型实时生成。本应用不设内容审核或过滤机制，生成内容由你所接入的模型服务按其规则产生，不代表开发者观点。本应用不提供心理咨询、医疗诊断、法律服务、投资建议或其他专业服务，生成内容不得作为上述专业意见使用。"},
            {"三、使用资格与未成年人保护", "你应年满 18 周岁，或已取得法定监护人同意并在其指导下使用。依据《中华人民共和国未成年人保护法》《未成年人网络保护条例》，本应用不设充值、打赏、抽奖、连续在线奖励等诱导性功能。未满 14 周岁用户的个人信息属于敏感个人信息，本应用仅在本地处理生日与对话文本。"},
            {"四、用户行为规范", "你不得利用本应用制作、复制、发布、传播下列内容：涉及未成年人的色情或性暗示内容；暴力、自伤、自杀的方法或教程；赌博、诈骗、传销、洗钱的操作指引；侵犯他人隐私、名誉、肖像或其他合法权益的内容；冒充他人或虚构身份实施欺诈的内容；其他违反法律法规的内容。角色扮演不构成对上述行为的豁免。"},
            {"五、第三方接口与费用", "本应用不自建服务器、不转售模型能力。你需自行填写第三方接口地址与密钥，相关费用由你与该服务商直接结算。接口的可用性、稳定性与内容合规由服务商负责，本应用仅负责发起请求并展示返回结果。"},
            {"六、内容与知识产权", "本应用的界面设计、程序代码归开发者所有。你输入的人设与对话内容归你所有；你应确保输入内容不侵犯他人权利。由模型生成的内容可能存在与他人作品相似的情形，你应在使用前自行判断并承担相应责任。"},
            {"七、服务变更、中断与终止", "开发者可因版本升级、安全维护或法律要求变更、暂停或终止部分功能。因不可抗力、网络故障、第三方接口调整导致的服务中断，开发者不承担赔偿责任。"},
            {"八、免责与责任限制", "本应用按“现状”提供。在法律允许的最大范围内，开发者不对生成内容的准确性、完整性、适用性作出任何明示或默示担保，亦不对你因信赖该内容而产生的损失承担责任。"},
            {"九、协议的更新", "本协议可能随版本更新而修订，修订后的协议将在启动页重新展示。你继续使用即视为接受修订后的协议。"},
            {"十一、数据备份、导出与导入", "本应用提供对话导出功能，生成的压缩包内含该对话的人设设定、消息记录、记忆摘要、头像与背景文件，不包含你的接口密钥、接口地址与模型名称（1.9.4 起不再写入接口地址与模型名）。压缩包仅做了防误改的混淆编码，不具备保密强度，请勿把它当作加密文件传播。压缩包仅保存在你选择的本地位置，本应用不上传、不留存副本。请自行保管该文件：文件被他人获取、转发、上传至网盘或云服务所导致的全部后果，由你自行承担。导入功能仅接受由本应用导出的正常压缩包；对来源不明、被篡改、损坏或非本应用生成的文件，本应用有权拒绝导入，因导入此类文件造成的失败、数据错乱或设备异常，本应用不承担责任。导入会新建一个对话，不会覆盖你已有的数据；导入前请你自行确认是否需要先备份现有内容。"},
            {"十二、第三方免费线路", "免费线路由第三方机构独立运营，与本应用开发者无隶属或合作关系，其可用性、限额、内容审核标准与隐私政策均由该第三方单方决定并可随时变更。开启免费线路前，本应用会出示风险提示，你确认后方可使用。你理解并同意：通过免费线路发送的对话内容将直接传输至第三方服务器，可能被记录、分析或用于其自身目的；第三方线路可能产生不准确、不适宜或与你设定不符的内容；线路可能随时中断、限速或停止服务。因使用免费线路产生的隐私泄露、内容争议、服务中断、费用或任何其他损失，由你自行承担。"},
            {"十三、语音合成与第三方引擎", "本应用的朗读功能依赖你设备上已安装的语音合成引擎（系统的或第三方的）。语音质量、发音准确性、离线可用性与数据处理方式由该引擎决定，本应用仅向其提交待朗读文本。若你选择的引擎需要联网，文本将被发送至该引擎服务商：例如「在线语音 · 百度」会把待朗读文本作为网址参数发送至 fanyi.baidu.com；相关风险由你自行判断并承担。本应用不存储朗读音频，也不对合成结果的准确性负责。"},
            {"十四、法律适用与争议解决", "本协议适用中华人民共和国法律。因本协议产生的争议，双方应友好协商解决；协商不成的，可向开发者所在地有管辖权的人民法院提起诉讼。"},
    };

    private static final String[][] PRIVACY_SECTIONS = {
            {"一、生成内容的风险", "大语言模型可能产生不准确、过时、片面、与你设定不符甚至冒犯性的内容，也可能虚构事实与引文。请勿将对话内容作为医疗、心理、法律、金融或人身安全决策的依据。如你正处于情绪危机，请立即联系身边可信任的人或当地专业机构。"},
            {"二、我们收集哪些信息", "（1）你填写的出生日期；（2）你创建的人设、对话名称与对话文本；（3）你导入的形象图片、背景图片或视频、背景音乐；（4）接口地址、模型名称与接口密钥。上述信息全部保存在你的设备本地，本应用不设账号体系，不上传至开发者服务器。本应用仅申请联网、网络状态与「安装未知应用」三项权限，其中「安装未知应用」只用于应用内下载并安装新版本。"},
            {"三、信息如何被使用", "出生日期仅用于推算“大致年龄”，并以文字形式随对话请求发送给你自行配置的模型服务，用于调整表达方式（免费线路不会收到该信息）；该推算仅用于调整提示词，不是实名年龄验证。对话文本、人设设定与记忆摘要随请求发送，用于生成回复；接口密钥仅用于向你指定的接口发起请求，并以系统密钥库（Android Keystore）加密后保存在本机。"},
            {"四、第三方处理与跨境传输", "对话内容将发送至你在设置中填写的接口（默认为 DeepSeek 公开接口）。该服务商可能位于中华人民共和国境外，其对数据的处理受其隐私政策约束。本应用不做中转、不落盘保存请求内容。若你不愿承担该风险，请勿使用本应用。"},
            {"五、保存期限与删除", "本地数据保存至你主动删除对话、清除应用数据或卸载本应用为止。删除对话会同时删除该对话的文本、记忆、声音与背景设置；卸载本应用会删除全部本地数据。"},
            {"六、年龄信息与分级保护", "若推算年龄大于 40 岁（出生年份可选 1930 年及以后），系统按“疑似故意报大年龄”处理，采用更保守的表达口径；若小于 10 岁，按儿童保护口径提示模型，避免恋爱、暴力、恐怖、自伤等不适宜内容；若小于 18 岁，进一步限制成人向内容。"},
            {"七、你的权利", "你可以随时在设置中查看或修改出生日期，删除任一对话及其全部数据，或通过“不同意并退出”撤回同意。撤回同意后，本应用不再向你配置的接口发送任何数据。"},
            {"八、安全措施与局限", "本应用采用本地存储、不设云端账号的方式降低泄露风险。但任何技术措施都无法保证绝对安全：设备丢失、系统被入侵、你自行导出文件均可能导致信息泄露，请自行妥善保管设备。"},
            {"九、免责声明", "因第三方接口故障、网络中断、模型输出错误、你自行修改接口地址或设备被他人使用造成的损失，由你自行承担。开发者不对对话内容的准确性、适用性作任何担保。"},
            {"十一、导出文件的处理", "导出对话时，本应用将所选对话的人设、消息、记忆、头像与背景文件打包为 ZIP 压缩包（其中对话内容仅做了混淆编码，并不具备加密强度，请勿把对话包当作保密文件传播），写入你在系统文件选择器中指定的位置。该文件不包含你的接口密钥、接口地址与模型名称。文件生成后即脱离本应用的管理范围：其存放位置、访问权限、备份与删除均由你自行负责。本应用不保留导出记录，也无法远程删除你已导出的文件。"},
            {"十二、免费线路的额外风险", "启用免费线路后，你的对话内容会被发送至第三方服务器，而非你在设置中填写的接口。该第三方可能位于境外，其数据处理行为不受本应用约束，也不受本声明承诺的保护范围覆盖。本应用无法获知、控制或删除第三方留存的任何数据。若你不接受该风险，请保持免费线路关闭，仅使用你自行配置的接口。"},
            {"十三、语音合成与引擎选择", "朗读功能调用你设备上的语音合成引擎。若该引擎为在线引擎，待朗读文本会离开设备——例如选择「在线语音 · 百度」时，文本会作为网址参数发送至 fanyi.baidu.com；若为离线引擎，文本仅在本机处理。你可以随时在声音设置中切换或停用引擎。除所选引擎外，本应用不收集、不上传朗读内容，也不保存合成音频文件。"},
            {"十四、责任划分", "本应用按“现状”提供，不作任何明示或默示担保。在法律允许的最大范围内，因你自行导出、转发、上传备份文件，自行填写或更换接口与密钥，自行启用第三方免费线路，自行安装或切换语音引擎，或自行修改设备与系统设置所导致的任何数据泄露、数据丢失、服务中断、费用支出及其他损失，均由你自行承担，开发者不承担赔偿责任。"},
            {"十五、联系我们", "如对本声明有疑问，可通过你获取本应用的渠道联系开发者。我们将在合理期限内答复。"},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme th = Theme.of(this);
        final String doc = getIntent().getStringExtra("doc");
        boolean terms = TERMS.equals(doc);

        FrameLayout root = new FrameLayout(this);
        root.addView(new FrostView(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) Theme.dp(this, 18f);
        col.setPadding(pad, (int) Theme.dp(this, 44f), pad, (int) Theme.dp(this, 240f));

        TextView num = U.text(this, terms ? "文件一 / 共两份" : "文件二 / 共两份", 11f, th.faint, U.MED);
        num.setLetterSpacing(0.12f);
        col.addView(num);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 12f);
        col.addView(U.text(this, terms ? "用户协议" : "免责声明与隐私说明", 29f, th.text, U.MED), lp);

        LinearLayout.LayoutParams meta = new LinearLayout.LayoutParams(-1, -2);
        meta.topMargin = (int) Theme.dp(this, 10f);
        col.addView(U.text(this, "版本 1.6.0　生效日期：2026 年 12 月 27 日", 11.5f, th.faint, U.REG), meta);

        LinearLayout.LayoutParams intro = new LinearLayout.LayoutParams(-1, -2);
        intro.topMargin = (int) Theme.dp(this, 10f);
        TextView lead = U.text(this, terms
                ? "请逐条阅读。这份协议写清了我们各自的权利、义务和不能做的事。"
                : "这份声明写清数据去哪、风险在哪、你有哪些权利。请在你按下“同意”之前读完。",
                12.5f, th.sub, U.REG);
        lead.setLineSpacing(Theme.dp(this, 5f), 1f);
        col.addView(lead, intro);

        String[][] sections = terms ? TERMS_SECTIONS : PRIVACY_SECTIONS;
        for (String[] sec : sections) {
            GlassBox card = new GlassBox(this).radius(18f);
            card.setPadding((int) Theme.dp(this, 14f), (int) Theme.dp(this, 14f),
                    (int) Theme.dp(this, 14f), (int) Theme.dp(this, 15f));
            card.addView(U.text(this, sec[0], 14f, th.text, U.MED));
            TextView body = U.text(this, sec[1], 12.8f, th.sub, U.REG);
            body.setLineSpacing(Theme.dp(this, 6f), 1f);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
            blp.topMargin = (int) Theme.dp(this, 8f);
            card.addView(body, blp);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
            clp.topMargin = (int) Theme.dp(this, 12f);
            col.addView(card, clp);
        }

        TextView tail = U.text(this, terms
                ? "点击下方“我已阅读并同意”，进入下一份文件。"
                : "点击下方“同意并继续”，进入出生日期填写。",
                11.5f, th.faint, U.REG);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = (int) Theme.dp(this, 18f);
        col.addView(tail, tlp);

        scroll.addView(col);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        GlassBox footer = new GlassBox(this).radius(20f);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.fill(th.liquid ? (th.night ? 0xB30B1424 : 0xB8F5FAFF) : (th.night ? 0xF20A1019 : 0xF7FFFFFF));
        footer.setPadding((int) Theme.dp(this, 12f), (int) Theme.dp(this, 12f),
                (int) Theme.dp(this, 12f), (int) Theme.dp(this, 12f));
        TextView hint = U.text(this, terms ? "两份文件需分别同意。" : "同意后才进入下一步。", 11.5f, th.faint, U.REG);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.bottomMargin = (int) Theme.dp(this, 8f);
        footer.addView(hint, hlp);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.END);
        PillButton quit = new PillButton(this, "不同意并退出", false);
        quit.setOnClickListener(v -> {
            getSharedPreferences(Store.PREF, MODE_PRIVATE).edit()
                    .putBoolean("agree_terms", false).putBoolean("agree_privacy", false).apply();
            finishAffinity();
        });
        PillButton ok = new PillButton(this, terms ? "我已阅读并同意" : "同意并继续", true);
        ok.setOnClickListener(v -> {
            if (terms) {
                getSharedPreferences(Store.PREF, MODE_PRIVATE).edit().putBoolean("agree_terms", true).apply();
                startActivity(new Intent(this, LegalActivity.class).putExtra("doc", PRIVACY));
            } else {
                getSharedPreferences(Store.PREF, MODE_PRIVATE).edit().putBoolean("agree_privacy", true).apply();
                startActivity(new Intent(this, AgeGateActivity.class));
            }
            finish();
        });
        btns.addView(quit, new LinearLayout.LayoutParams(0, (int) Theme.dp(this, 50f), 1f));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(0, (int) Theme.dp(this, 50f), 1f);
        gap.leftMargin = (int) Theme.dp(this, 10f);
        btns.addView(ok, gap);
        LinearLayout.LayoutParams bt = new LinearLayout.LayoutParams(-1, -2);
        bt.topMargin = (int) Theme.dp(this, 8f);
        footer.addView(btns, bt);

        View solid = new View(this);
        if (th.liquid) {
            solid.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, Theme.withAlpha(th.bgBottom, 0.90f)}));
        } else {
            solid.setBackgroundColor(th.night ? 0xFF05070C : 0xFFEDF3FC);
        }
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, (int) Theme.dp(this, 120f));
        slp.gravity = Gravity.BOTTOM;
        root.addView(solid, slp);
        FadeView fade = new FadeView(this, new int[]{0x00000000,
                th.liquid ? Theme.withAlpha(th.bgBottom, 0.92f) : (th.night ? 0xFF05070C : 0xFFEDF3FC)});
        FrameLayout.LayoutParams ffp = new FrameLayout.LayoutParams(-1, (int) Theme.dp(this, 120f));
        ffp.gravity = Gravity.BOTTOM;
        ffp.bottomMargin = (int) Theme.dp(this, 116f);
        root.addView(fade, ffp);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-1, -2);
        flp.gravity = Gravity.BOTTOM;
        flp.setMargins((int) Theme.dp(this, 8f), 0, (int) Theme.dp(this, 8f), (int) Theme.dp(this, 14f));
        root.addView(footer, flp);
        setContentView(root);
    }
}
