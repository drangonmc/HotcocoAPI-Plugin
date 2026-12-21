package cn.hotcoco.api.command;

/** 只撤销本次注册。可重复调用，所属插件停用时也会自动撤销。 */
@FunctionalInterface
public interface Registration extends AutoCloseable {
    @Override void close();
}
