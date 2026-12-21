package com.lostfound.project.config.seed;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.entity.Guide;
import com.lostfound.project.entity.Notice;
import com.lostfound.project.entity.Notification;
import com.lostfound.project.entity.User;
import com.lostfound.project.mapper.GuideMapper;
import com.lostfound.project.mapper.NoticeMapper;
import com.lostfound.project.mapper.NotificationMapper;
import com.lostfound.project.mapper.UserMapper;

import java.time.LocalDateTime;

/**
 * 公告与帮助指南种子数据。
 * 公告为富文本 HTML（与 init.sql 存量公告一致），其中证件类集中招领公告由 init.sql 提供；
 * 指南覆盖发布/认领/证件核验/逾期/线下材料/平台说明六类共 16 条；
 * 公告发布时按真实逻辑向全体用户广播一条 NOTICE 站内通知
 */
public class SeedContent {

    private final NoticeMapper noticeMapper;
    private final GuideMapper guideMapper;
    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;

    public SeedContent(NoticeMapper noticeMapper, GuideMapper guideMapper,
                NotificationMapper notificationMapper, UserMapper userMapper) {
        this.noticeMapper = noticeMapper;
        this.guideMapper = guideMapper;
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
    }

    public void seed(SeedContext ctx) {
        seedNotices(ctx);
        seedGuides();
    }

    // ---------------------------------------------------------------- 公告

    private void seedNotices(SeedContext ctx) {
        Long staff = ctx.users.get("staff");

        // 公告二：招领处服务时间调整与自助登记终端上线（staff 发布）
        Notice terminal = notice("关于失物招领处服务时间调整与自助登记终端上线的通知",
                "<p>自本周起，各校区失物招领处服务时间调整为<b>工作日 8:30-17:30</b>，"
                        + "周末 9:30-16:30（午间保留值班窗口）。</p>"
                        + "<p>主校区行政楼一楼大厅的<b>自助登记终端</b>已上线，支持刷校园卡自助登记拾获物品、"
                        + "查询在库物品与打印认领凭证，可减少现场排队等候。</p>"
                        + "<p>实物领取仍需人工核验，请携带本人有效证件前往窗口办理。</p>",
                "staff", staff, 0, ctx.daysAgo(20, 9, 30));
        if (terminal != null) {
            broadcast(terminal, ctx.daysAgo(20, 9, 30));
        }

        // 公告三：长期无人认领物品集中清理（platform / admin 发布）
        notice("关于长期无人认领实物集中清理的公告",
                "<p>平台将对入库超过<b>90 天</b>仍无人认领的实物开展年度集中清理。清理清单将在各校区失物招领处现场公示 15 天，"
                        + "公示期满仍无人认领的物品将按学校有关规定统一处置：证件卡类移交发证机关，"
                        + "贵重物品移交保卫处登记保管，其余物品公益捐赠。</p>"
                        + "<p>请曾在校园内遗失物品的师生尽快登录平台检索历史招领信息，并携带有效证件前往招领处认领，避免损失。</p>"
                        + "<p>如有疑问请前往失物招领处现场咨询。</p>",
                "platform", ctx.users.get("admin"), 0, ctx.daysAgo(35, 10, 0));
    }

    /** 幂等发布公告：已存在时返回 null，新发布返回实体（含 ID，供广播关联） */
    private Notice notice(String title, String content, String type, Long publisherId,
                          int isTop, LocalDateTime publishTime) {
        if (noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getTitle, title)) > 0) {
            return null;
        }
        Notice notice = new Notice();
        notice.setTitle(title);
        notice.setContent(content);
        notice.setType(type);
        notice.setPublisherId(publisherId);
        notice.setIsTop(isTop);
        notice.setStatus(1);
        notice.setPublishTime(publishTime);
        notice.setCreateTime(publishTime);
        notice.setUpdateTime(publishTime);
        noticeMapper.insert(notice);
        return notice;
    }

    /** 公告广播：向全体用户发一条 NOTICE 站内通知（镜像公告发布逻辑） */
    private void broadcast(Notice notice, LocalDateTime time) {
        for (User user : userMapper.selectList(null)) {
            if (notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                    .eq(Notification::getUserId, user.getId())
                    .eq(Notification::getType, NotifyType.NOTICE)
                    .eq(Notification::getBizType, "notice")
                    .eq(Notification::getBizId, notice.getId())) > 0) {
                continue;
            }
            Notification n = new Notification();
            n.setUserId(user.getId());
            n.setType(NotifyType.NOTICE);
            n.setTitle("平台公告");
            n.setContent("平台发布新公告：" + notice.getTitle() + "，详情请查看公告中心。");
            n.setBizType("notice");
            n.setBizId(notice.getId());
            n.setIsRead(0);
            n.setCreateTime(time);
            n.setUpdateTime(time);
            notificationMapper.insert(n);
        }
    }

    // ---------------------------------------------------------------- 帮助指南

    private void seedGuides() {
        guide("publish", 1, "发布寻物启事有哪些技巧可以提高找回率？",
                "<p>① 尽量写清<b>物品独有特征</b>（磨损、贴纸、标记、设备名等），这是认领核验的关键依据；"
                        + "② 补充丢失的时间段与常去地点；③ 上传能体现特征的清晰照片；"
                        + "④ 发布后保持站内消息畅通，AI 匹配命中时会第一时间推送提醒。</p>");
        guide("publish", 2, "拾获物品后应该怎么发布招领信息？",
                "<p>拾获物品后请尽快在「发布招领」提交登记：填写物品名称、拾获时间地点并上传照片，"
                        + "平台会自动进行图像识别并填充品牌、颜色、特征等要素。无法及时送交的物品可先线上登记，"
                        + "贵重物品请尽快送交失物招领处代管。</p>");
        guide("publish", 3, "发布信息时图片拍摄有什么建议？",
                "<p>① 光线充足、对焦清晰，尽量拍摄 2-3 个角度；② 带有磨损、标记等特征的位置单独补一张特写；"
                        + "③ 证件卡类请对姓名、证件号等敏感信息打码后上传；④ 不要使用网图，实物一致是认领核验的基础。</p>");
        guide("claim", 4, "认领物品时需要提供哪些信息？",
                "<p>提交认领申请时必须填写<b>物品独有特征描述</b>，例如磨损位置、内部物品、自定义设置等只有失主知道的细节。"
                        + "描述越具体，拾获方核验越快。描述与实物不符的申请会被拒绝。</p>");
        guide("claim", 5, "什么是归还双确认？",
                "<p>认领验证通过后，归还需双方各确认一次：拾获方确认「已交还」、认领方确认「已收到」，"
                        + "两次确认完成后归还流程结束，物品状态更新为已归还。双确认用于避免归还纠纷，"
                        + "请在物品实际交接时再点击确认。</p>");
        guide("claim", 6, "认领申请被拒绝后怎么办？",
                "<p>可以补充更准确的独有特征描述后重新申请；如果确信物品是自己的、对核验结果有异议，"
                        + "可在认领中心对该申请发起争议，由平台管理员介入仲裁，仲裁结果会以站内信通知双方。</p>");
        guide("credential", 7, "证件卡类物品如何认领？",
                "<p>校园卡、身份证、银行卡等证件卡类物品不支持纯线上认领：请先线上提交申请，"
                        + "再携带本人有效证件到失物招领处，由工作人员核对信息并完成证件核验留痕后领回。"
                        + "证件类信息在平台内均脱敏展示。</p>");
        guide("credential", 8, "证件核验需要携带什么材料？",
                "<p>请携带<b>本人身份证</b>；校园卡类认领建议同时携带学生证或提供学号。"
                        + "工作人员将核对姓名、证件号与卡面信息一致性，核验过程会留痕记录，"
                        + "非本人不得代领（未成年人等特殊情况请提前联系招领处）。</p>");
        guide("credential", 9, "银行卡、社保卡等资金类物品有什么特殊规定？",
                "<p>银行卡、社保卡涉及资金与个人信息安全，一律不支持线上核验通过，"
                        + "必须由持卡人本人携带身份证到失物招领处登记核验后领回。"
                        + "长期无人认领的卡片将移交发证银行或相关机构处理。</p>");
        guide("overdue", 10, "实物入库后保管多长时间？",
                "<p>送交失物招领处入库的实物保管期为<b>90 天</b>（可在平台参数中调整），"
                        + "自入库之日起计算。保管期内可随时携有效证件认领；临近到期平台会向拾获人提醒。</p>");
        guide("overdue", 11, "超过保管期限的物品如何处理？",
                "<p>入库超 90 天无人认领的物品将转为<b>逾期上交</b>状态，线上招领信息关闭，"
                        + "实物转入长期保管柜；平台将定期集中公示清理，证件类移交发证机关，"
                        + "贵重物品移交保卫处，其余按学校规定处置。</p>");
        guide("material", 12, "失物招领处在哪里？值班时间？",
                "<p>主校区：行政楼一楼 101 室（工作日 8:30-17:30，周末 9:30-16:30）；"
                        + "东校区：东教学楼一楼服务大厅（工作日 9:00-17:00）。"
                        + "法定节假日值班安排以公告为准。</p>");
        guide("material", 13, "如何与拾获人联系？",
                "<p>平台不展示双方手机号等联系方式，请通过「认领申请」与站内消息沟通交接事宜，"
                        + "约定归还时建议选择招领处、宿舍楼值班室等有监控的公共场所。"
                        + "请注意保护个人隐私，不要在公开描述中留手机号。</p>");
        guide("other", 14, "AI 匹配是怎么工作的？",
                "<p>平台会对招领与寻物信息进行多模态智能比对，从<b>类别、时间、地点、特征</b>四个维度打分并加权汇总，"
                        + "生成匹配报告（含各维度评分、判定依据与疑点提示），辅助双方判断是否为同一物品。</p>");
        guide("other", 15, "匹配分数达到多少会推送提醒？",
                "<p>总分达到平台设定的<b>推送阈值（默认 75 分）</b>时，系统会同时向失主与拾获方推送「匹配命中提醒」；"
                        + "低于阈值的匹配只保留在匹配报告中，可自行查看。分数仅供参考，认领以特征核验为准。</p>");
        guide("other", 16, "我的个人信息安全吗？",
                "<p>证件卡类标题与描述在展示侧自动脱敏（如卡号仅保留首尾位）；联系方式不公开，"
                        + "认领核验记录仅当事人与管理员可见；证件核验留痕数据落库后不可修改，全程可追溯。</p>");
    }

    private void guide(String category, int sortOrder, String question, String answer) {
        if (guideMapper.selectCount(Wrappers.<Guide>lambdaQuery()
                .eq(Guide::getQuestion, question)) > 0) {
            return;
        }
        Guide guide = new Guide();
        guide.setCategory(category);
        guide.setQuestion(question);
        guide.setAnswer(answer);
        guide.setSortOrder(sortOrder);
        guide.setStatus(1);
        guideMapper.insert(guide);
    }
}
