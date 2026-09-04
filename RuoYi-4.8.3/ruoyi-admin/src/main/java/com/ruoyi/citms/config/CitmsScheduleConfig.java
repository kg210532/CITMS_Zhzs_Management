package com.ruoyi.citms.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * CITMS 定时任务开关（新增配置类，不改动若依框架内核）
 *
 * <p>经核查，本项目（RuoYi 4.8.3 非分离版）源码中无任何 @EnableScheduling / @Scheduled，
 * 即默认不启用 Spring 定时调度。P4 的审核超时提醒（AuditTimeoutTask）依赖 @Scheduled，
 * 因此以「新增配置类」的方式开启，遵守「只增不改框架文件」红线——
 * 本类位于 com.ruoyi.citms.config，会被 @SpringBootApplication 的组件扫描覆盖。</p>
 *
 * @author CITMS
 */
@Configuration
@EnableScheduling
public class CitmsScheduleConfig
{
}
