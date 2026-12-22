package com.ddh.jsbHelper;

import org.json.JSONArray;
import org.json.JSONObject;

/** 仅 BuildConfig.DEBUG 下由 Intent 显式开启的界面演示数据；正式包不可达。 */
final class Demo {
    static boolean enabled = false;
    private Demo() {}

    static JSONArray tasks() {
        JSONArray a = new JSONArray();
        a.put(task("d1", "聚焦高质量发展：各地推进重点项目落地", 5, 1, 1, 0, 0, 0, "https://mznb.app3w.cn/demo1.jpg", 3, "2", "2026-12-23 10:30:00", "2026-12-23 18:00:00"));
        a.put(task("d2", "冬季民生保障工作持续推进 多地发布便民举措", 4, 0, 0, 0, 0, 0, "https://mznb.app3w.cn/demo2.jpg", 23, "1", "2026-12-23 09:10:00", "2026-12-23 23:00:00"));
        a.put(task("d3", "数字经济赋能产业升级 新业态加速成长", 1 | 4, 0, 0, 1, 0, 0, "https://mznb.app3w.cn/demo3.jpg", 1, "3", "2026-12-22 15:20:00", "2026-12-23 16:00:00"));
        a.put(task("d4", "评论：以实干担当书写高质量发展新篇章", 8, 0, 0, 0, 0, 0, "https://mznb.app3w.cn/demo4.jpg", 2, "1", "2026-12-22 11:05:00", "2026-12-23 12:00:00"));
        a.put(task("d5", "文化传承焕发新活力 传统技艺走进现代生活", 0, 0, 0, 0, 0, 1, "https://mznb.app3w.cn/demo5.jpg", 4, "4", "2026-12-21 17:40:00", ""));
        return a;
    }

    private static JSONObject task(String id, String title, int isType, int c, int l, int s, int ci, int li, String cover, int urlType, String serviceId, String create, String expire) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id).put("title", title).put("shortTitle", "").put("isType", isType)
                    .put("commentStatus", c).put("likeStatus", l).put("shareStatus", s).put("cincStatus", ci).put("lincStatus", li)
                    .put("coverImg", cover).put("createTime", create).put("expireAt", expire).put("urlType", urlType)
                    .put("serviceId", serviceId).put("columnName", serviceId.equals("2") ? "主场" : serviceId.equals("3") ? "时事" : serviceId.equals("4") ? "视频" : "推荐")
                    .put("wechatArticleUrl", "https://mznb.app3w.cn").put("releaseType", 0)
                    .put("tagIds", "t1,t2").put("tagNames", "民生,经济");
        } catch (Exception ignored) {}
        return o;
    }

    static JSONArray tags() {
        JSONArray a = new JSONArray();
        for (int i = 0; i < 8; i++) {
            JSONObject t = new JSONObject();
            try { t.put("id", "t" + (i + 1)).put("tagName", new String[]{"民生", "经济", "文化", "科技", "体育", "教育", "生态", "乡村振兴"}[i]); } catch (Exception ignored) {}
            a.put(t);
        }
        return a;
    }

    static JSONObject user() {
        JSONObject o = new JSONObject();
        try { o.put("name", "演示用户").put("userName", "demo").put("userId", "demo-001").put("telephone", "138****8000"); } catch (Exception ignored) {}
        return o;
    }

    static JSONObject rank() {
        JSONObject o = new JSONObject();
        try { o.put("integralSum", 1280).put("integralSumGlobalRank", 126).put("integralSumZhongduiRank", 8).put("integralToutiaoRank", 12).put("integralCommentRank", 5).put("integralLikeRank", 9).put("integralShareRank", 3).put("integralBereadRank", 21); } catch (Exception ignored) {}
        return o;
    }

    static JSONObject mp() {
        JSONObject o = new JSONObject();
        try { o.put("personalCommentToday", 6).put("personalLikeToday", 8).put("personalShareToday", 4).put("personalBereadToday", 15)
                .put("personalCommentSum", 168).put("personalLikeSum", 210).put("personalShareSum", 96).put("personalBereadSum", 806); } catch (Exception ignored) {}
        return o;
    }

    static JSONObject un() {
        JSONObject o = new JSONObject();
        try { o.put("toutiaoUnfinish", 4).put("zhuchangUnfinish", 2); } catch (Exception ignored) {}
        return o;
    }
}
