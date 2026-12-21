package com.lostfound.project.agent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.*;
import com.lostfound.project.config.BochaProperties;
import com.lostfound.project.dto.*;
import com.lostfound.project.entity.*;
import com.lostfound.project.mapper.GuideMapper;
import com.lostfound.project.service.*;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.function.BooleanSupplier;

/** All model tools read real business data. Writes are prepared for explicit UI confirmation. */
@Service
@RequiredArgsConstructor
public class AgentToolService {
    private final ObjectMapper json;
    private final FoundItemService found;
    private final LostItemService lost;
    private final ClaimService claims;
    private final CategoryService categories;
    private final LocationService locations;
    private final GuideMapper guides;
    private final VisionService vision;
    private final AgentVectorSearchService vectors;
    private final BochaProperties bocha;
    public static Map<String,Object> schema(String name, String description, Map<String,Object> props, String... required) {
        return Map.<String,Object>of("type","function","function",Map.<String,Object>of("name",name,"description",description,"parameters",
                Map.<String,Object>of("type","object","properties",props,"required",required)));
    }
    private static Map<String,Object> str(String description) { return Map.<String,Object>of("type","string","description",description); }
    public List<Map<String,Object>> definitions() {
        List<Map<String,Object>> list=new ArrayList<>();
        list.add(schema("create_plan","先制定3-5步任务计划，最后一步必须为汇总结果。每步写具体人话。",
                Map.<String,Object>of("steps",Map.<String,Object>of("type","array","minItems",2,"maxItems",6,"items",Map.<String,Object>of("type","string"))),"steps"));
        list.add(schema("update_step","开始执行或完成计划步骤；不能把失败步骤说成已完成。汇总正文前启动最后一步。",
                Map.<String,Object>of("stepId",str("计划步骤编号，如1"),"status",Map.<String,Object>of("type","string","enum",List.of("running","completed","failed"))),"stepId","status"));
        Map<String,Object> query=Map.<String,Object>of("stepId",str("所属计划步骤编号"),"query",str("简洁具体的检索词；根据多轮信息和视觉特征补全"),
                "type",Map.<String,Object>of("type","string","enum",List.of("found","lost","all","guide")));
        list.add(schema("query_items","关键词查询平台真实公开招领、寻物和办事指南，适合精确地点或物品名称。",query,"stepId","query","type"));
        list.add(schema("vector_search","调用真实BGE 1024维向量检索，与关键词查询互补。图文匹配时先理解图片，再以视觉语义描述检索。分数是余弦相似度，不是找回概率。",query,"stepId","query","type"));
        list.add(schema("understand_image","用Qwen视觉模型真实识别本对话上传图片，返回颜色、品牌、型号、独有特征等结构化结果。禁止猜测没有上传的图片。",
                Map.<String,Object>of("stepId",str("所属步骤"),"imageIndex",Map.<String,Object>of("type","integer","description","本对话图片下标，从0开始")),"stepId","imageIndex"));
        list.add(schema("get_dictionaries","登记前查询真实分类与地点字典，不能编造ID。",Map.<String,Object>of("stepId",str("所属步骤")),"stepId"));
        list.add(schema("query_my_records","分页查询当前用户自己的发布和认领申请及真实状态，每类10条，返回总量与页码；需要完整记录时继续翻页。",Map.<String,Object>of("stepId",str("所属步骤"),"page",Map.<String,Object>of("type","integer","minimum",1)),"stepId"));
        list.add(schema("get_item_detail","获取真实物品详情，核对当前状态与特征。",
                Map.<String,Object>of("stepId",str("所属步骤"),"type",Map.<String,Object>of("type","string","enum",List.of("found","lost")),"id",Map.<String,Object>of("type","integer")),"stepId","type","id"));
        list.add(schema("web_search","真实博查联网搜索，仅对平台指南未涵盖的公开流程问题补充；无密钥/网络失败会如实报告。",
                Map.<String,Object>of("stepId",str("所属步骤"),"query",str("公开网络检索词")),"stepId","query"));
        Map<String,Object> fields=new LinkedHashMap<>();
        fields.put("stepId",str("所属步骤")); fields.put("type",Map.<String,Object>of("type","string","enum",List.of("found","lost")));
        fields.put("title",str("用户确认的物品名称，不超过50字"));fields.put("description",str("整合多轮补充的真实描述，不编造未知信息"));
        fields.put("categoryId",Map.<String,Object>of("type","integer"));fields.put("locationId",Map.<String,Object>of("type","integer"));
        fields.put("time",str("用户给出的拾获/丢失时间，yyyy-MM-dd HH:mm:ss；未知时不要调用此工具，应继续追问"));fields.put("locationDetail",str("地点补充，可为空"));
        fields.put("imageIndexes",Map.<String,Object>of("type","array","items",Map.<String,Object>of("type","integer"),"description","仅选择属于本次登记物品的图片下标。不属于同一物品/不确定则为空，不能混入上一件物品照片。"));
        list.add(schema("prepare_registration","将已补全的物品信息结构化成可核对登记草稿。只有用户确认按钮后才写入，未确认绝不能说登记成功。必须先查字典；缺少真实时间/地点/物品描述就继续追问。",fields,"stepId","type","title","description","categoryId","locationId","time"));
        list.add(schema("prepare_close_record","准备关闭当前用户自己的记录，先查询核实ID和状态，点击确认后才变更。已归还和已找到必须沿用认领核验流程，不能直接改状态。",
                Map.<String,Object>of("stepId",str("所属步骤"),"type",Map.<String,Object>of("type","string","enum",List.of("found","lost")),"id",Map.<String,Object>of("type","integer"),"reason",str("用户给出的关闭原因")),"stepId","type","id","reason"));
        return list;
    }
    public Object execute(String name, JsonNode args, Long userId, List<String> images, BooleanSupplier cancelled) throws Exception {
        if (cancelled.getAsBoolean()) throw new InterruptedException();
        String type=args.path("type").asText("all"), query=args.path("query").asText("");
        return switch(name) {
            case "query_items" -> query(query,type);
            case "vector_search" -> vectors.search(query,type,cancelled);
            case "understand_image" -> {
                int i=args.path("imageIndex").asInt(-1);
                if (i<0 || i>=images.size()) throw new IllegalArgumentException("这轮对话没有对应图片，请先上传物品照片");
                VisionRecognizeRequest request=new VisionRecognizeRequest();request.setFileUrl(images.get(i));
                yield vision.recognize(request,userId,cancelled);
            }
            case "get_dictionaries" -> Map.<String,Object>of("categories",categories.list().stream().filter(c->Objects.equals(c.getStatus(),1)).map(c->Map.<String,Object>of("id",c.getId(),"name",categories.buildFullPath(c.getId()))).toList(),
                    "locations",locations.list().stream().filter(l->Objects.equals(l.getStatus(),1)).map(l->Map.<String,Object>of("id",l.getId(),"name",locations.buildFullPath(l.getId()))).toList());
            case "query_my_records" -> {
                int page=Math.max(1,args.path("page").asInt(1));
                ItemMineQuery itemQuery=new ItemMineQuery();itemQuery.setPageNum(page);
                ClaimQuery claimQuery=new ClaimQuery();claimQuery.setPageNum(page);
                yield Map.<String,Object>of("found",found.mine(itemQuery,userId),"lost",lost.mine(itemQuery,userId),"claims",claims.mine(claimQuery,userId),"page",page,"scopeNote","每类每页10条，完整数量以total字段为准，可继续查询下一页。","recordsUrl","/profile/publish","claimsUrl","/claim");
            }
            case "get_item_detail" -> "found".equals(type) ? found.detail(args.path("id").asLong(),userId,false,false) : lost.detail(args.path("id").asLong(),userId,false,false);
            case "web_search" -> web(query);
            case "prepare_registration" -> prepare(args,images);
            case "prepare_close_record" -> {
                long id=args.path("id").asLong();
                if ("found".equals(type)) { var item=found.getById(id); if(item==null || !userId.equals(item.getUserId())) throw new IllegalArgumentException("只能管理自己发布的记录"); }
                else { var item=lost.getById(id); if(item==null || !userId.equals(item.getUserId())) throw new IllegalArgumentException("只能管理自己发布的记录"); }
                yield Map.<String,Object>of("action",Map.<String,Object>of("id",UUID.randomUUID().toString(),"type","close_record","title","确认关闭记录 #"+id,"description",args.path("reason").asText(),"buttonLabel","确认关闭","fields",json.convertValue(args,Map.class),"status","pending"));
            }
            default -> throw new IllegalArgumentException("未知工具："+name);
        };
    }
    private Map<String,Object> query(String keyword,String type) {
        ItemHallQuery q=new ItemHallQuery();q.setKeyword(keyword);q.setPageSize(5);
        List<Map<String,Object>> items=new ArrayList<>();
        if (List.of("all","found").contains(type)) for (var i:found.hallPage(q).getRecords()) {
            Map<String,Object> row=json.convertValue(i,Map.class);row.put("url","/found/"+i.getId());row.put("type","found");items.add(row);
        }
        if (List.of("all","lost").contains(type)) for (var i:lost.hallPage(q).getRecords()) {
            Map<String,Object> row=json.convertValue(i,Map.class);row.put("url","/lost/"+i.getId());row.put("type","lost");items.add(row);
        }
        if (List.of("all","guide").contains(type)) for(var g:guides.selectList(Wrappers.<Guide>lambdaQuery().eq(Guide::getStatus,1)
                .and(w->w.like(Guide::getQuestion,keyword).or().like(Guide::getAnswer,keyword)).last("LIMIT 5"))) {
            items.add(Map.<String,Object>of("id",g.getId(),"type","guide","title",g.getQuestion(),"url","/guide?focus="+g.getId(),"summary",Jsoup.parse(g.getAnswer()).text()));
        }
        return Map.<String,Object>of("summary","已查询平台，命中 "+items.size()+" 条","items",items);
    }
    private Object prepare(JsonNode args,List<String> images) {
        if (args.path("title").asText().isBlank() || args.path("description").asText().isBlank()) throw new IllegalArgumentException("请补充物品名称和描述");
        var category=categories.getById(args.path("categoryId").asLong());var location=locations.getById(args.path("locationId").asLong());
        if (category==null || !Objects.equals(category.getStatus(),1) || location==null || !Objects.equals(location.getStatus(),1)) throw new IllegalArgumentException("分类或地点无效，请查询字典后补充");
        java.time.LocalDateTime.parse(args.path("time").asText(),java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Map<String,Object> fields=json.convertValue(args,Map.class);
        List<String> selected=new ArrayList<>();
        for(var index:args.path("imageIndexes")) { int i=index.asInt(-1);if(i<0 || i>=images.size())throw new IllegalArgumentException("登记图片下标无效，请重新核对");if(!selected.contains(images.get(i)))selected.add(images.get(i)); }
        fields.put("images",selected);fields.remove("imageIndexes");fields.put("categoryName",categories.buildFullPath(category.getId()));fields.put("locationName",locations.buildFullPath(location.getId()));
        return Map.<String,Object>of("action",Map.<String,Object>of("id",UUID.randomUUID().toString(),"type","register","title","核对并登记"+("lost".equals(args.path("type").asText())?"寻物启事":"拾获招领"),
                "description","信息将提交审核；核对后点击确认登记。","buttonLabel","确认登记","fields",fields,"status","pending"));
    }
    private Object web(String query) throws Exception {
        if (!bocha.isConfigured()) throw new IllegalStateException("联网搜索缺少有效的 Bocha API Key，当前不能联网检索");
        HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        var request=HttpRequest.newBuilder(URI.create(bocha.getBaseUrl())).timeout(Duration.ofMillis(bocha.getTimeoutMs()))
                .header("Authorization","Bearer "+bocha.getApiKey()).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.<String,Object>of("query",query,"summary",true,"count",5)))).build();
        var response=http.send(request,HttpResponse.BodyHandlers.ofString());
        JsonNode root=json.readTree(response.body());
        if(response.statusCode()!=200 || (root.has("code") && root.path("code").asInt()!=200)) throw new IllegalStateException("联网搜索失败 HTTP "+response.statusCode()+"："+root.path("msg").asText(root.path("message").asText("请检查搜索服务额度或权限")));
        List<Map<String,Object>> items=new ArrayList<>();
        for(var item:root.path("data").path("webPages").path("value")) items.add(Map.<String,Object>of("id",item.path("url").asText(),"title",item.path("name").asText(),"url",item.path("url").asText(),"type","web","summary",item.path("summary").asText(item.path("snippet").asText())));
        return Map.<String,Object>of("summary","已联网检索，找到 "+items.size()+" 个来源","items",items);
    }
}
