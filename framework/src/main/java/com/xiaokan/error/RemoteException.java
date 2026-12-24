package com.xiaokan.error;

/**
 * 第三方服务异常：调用第三方服务（MinerU / S3 / MQ / 向量库等）出错（C 类）
 */
public class RemoteException extends AbstractException {

    public RemoteException(IErrorCode errorCode) {
        this(null, null, errorCode);
    }

    public RemoteException(String message) {
        this(message, null, BaseErrorCode.REMOTE_ERROR);
    }

    public RemoteException(String message, Throwable throwable) {
        this(message, throwable, BaseErrorCode.REMOTE_ERROR);
    }

    public RemoteException(String message, Throwable throwable, IErrorCode errorCode) {
        super(message, throwable, errorCode);
    }
}