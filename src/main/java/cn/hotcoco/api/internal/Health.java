package cn.hotcoco.api.internal;

import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.concurrent.RejectedExecutionException;
import javax.net.ssl.SSLException;

/** 只显示固定提示，不转发远程服务返回的原文。 */
record Health(String label, boolean ready) {
    static Health result(Throwable error) {
        if (error == null) return new Health("正常", true);
        for (var cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof RejectedExecutionException) return new Health("繁忙或正在停服", false);
            if (cause instanceof UnknownHostException) return new Health("请检查主机名", false);
            if (cause instanceof SSLException) return new Health("请检查 TLS 和证书", false);
            if (cause instanceof SQLException sql) {
                if (sql.getErrorCode() == 1045) return new Health("请检查账号、密码和授权", false);
                if (sql.getErrorCode() == 1049) return new Health("请检查库名及是否已建库", false);
            }
        }
        return new Health("连接失败，请检查服务、配置和权限", false);
    }
}
