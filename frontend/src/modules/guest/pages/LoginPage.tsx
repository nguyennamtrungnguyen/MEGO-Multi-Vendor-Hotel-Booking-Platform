import React, { useState, useEffect } from "react";
import { useSearchParams, useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import {
  LoginHero,
  LoginForm,
  ChristmasLoginHero,
  ChristmasFormWrapper,
  NewYearLoginHero,
  NewYearFormWrapper,
  FestivalAuthWrapper,
  FestivalAuthHero,
} from "../components/login";
import { useAppDispatch, useAppSelector } from "../../../stores/store";
import { loginSuccess } from "../../../stores/authSlice";
import {
  AuthService,
  AuthApiError,
  getPostLoginPath,
} from "../../../services/auth.service";
import { useTheme } from "../../../contexts/ThemeContext";

export const LoginPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const dispatch = useAppDispatch();
  const [searchParams] = useSearchParams();
  const { isFestival, currentEvent } = useTheme();

  const { isAuthenticated, user } = useAppSelector((state) => state.auth);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  // Redirect nội bộ (nếu có) — getPostLoginPath sẽ chặn open redirect
  const explicitRedirect =
    searchParams.get("redirect") ||
    (location.state as { from?: string } | undefined)?.from ||
    null;

  // Redirect if already authenticated
  useEffect(() => {
    if (isAuthenticated) {
      navigate(getPostLoginPath(user?.role, explicitRedirect), {
        replace: true,
      });
    }
  }, [isAuthenticated, user?.role, navigate, explicitRedirect]);

  useEffect(() => {
    document.title = `Đăng nhập tài khoản | ${isFestival ? currentEvent.name : "MeGo Khách sạn & Resort"}`;
    window.scrollTo(0, 0);
  }, [isFestival, currentEvent.name]);

  // Form submit handler — POST /api/auth/login
  const handleLoginSubmit = async (values: {
    identifier: string;
    password: string;
    rememberMe: boolean;
  }) => {
    setIsLoading(true);
    setErrorMessage(null);

    const email = values.identifier.trim().toLowerCase();

    try {
      const res = await AuthService.login({ email, password: values.password });

      toast.success(res.message || "Đăng nhập thành công!", {
        position: "top-right",
        autoClose: 3000,
      });

      dispatch(loginSuccess({ user: AuthService.toAuthUser(res), token: res.jwt }));
    } catch (err) {
      const message =
        err instanceof Error ? err.message : "Đăng nhập thất bại.";

      if (
        err instanceof AuthApiError &&
        err.status === 403 &&
        message.toLowerCase().includes("xác minh")
      ) {
        try {
          await AuthService.resendOtp(email);
          toast.info("Tài khoản chưa xác minh. Mã OTP mới đã được gửi tới email của bạn.");
        } catch {
          // Vẫn chuyển trang
        }
        const params = new URLSearchParams({ email });
        if (explicitRedirect) params.set("redirect", explicitRedirect);
        navigate(`/verify-email?${params.toString()}`);
        return;
      }

      setErrorMessage(message);
    } finally {
      setIsLoading(false);
    }
  };

  // Social OAuth click handler
  const handleSocialClick = (provider: "google" | "facebook" | "apple") => {
    const providerNames = {
      google: "Google OAuth 2.0",
      facebook: "Facebook Login",
      apple: "Apple ID",
    };
    toast.info(
      `Cổng đăng nhập qua ${providerNames[provider]} chưa được hỗ trợ. Vui lòng đăng nhập bằng Email.`,
      { autoClose: 4000 }
    );
  };

  const registerUrl = `/register${searchParams.toString() ? `?${searchParams.toString()}` : ""}`;
  const isChristmas = isFestival && currentEvent.id === "christmas";
  const isNewYear = isFestival && (currentEvent.id === "new_year" || currentEvent.id === "tet");

  return (
    <div
      className="relative min-h-[calc(100vh-140px)] py-6 sm:py-10 lg:py-12 px-4 sm:px-6 lg:px-8 flex items-center justify-center overflow-hidden transition-colors duration-300"
      style={{
        backgroundColor: "var(--bg-page)",
      }}
    >
      {/* Ambient Decorative Glow */}
      <div
        className="pointer-events-none absolute -top-24 -left-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.accentColor : "#3B82F6" }}
      />
      <div
        className="pointer-events-none absolute -bottom-24 -right-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.colors.primary : "#6366F1" }}
      />

      <div
        className="relative z-10 w-full max-w-[1240px] rounded-[32px] border shadow-[0_24px_60px_-15px_rgba(15,23,42,0.12)] overflow-hidden grid grid-cols-1 lg:grid-cols-[1.12fr_1fr] items-stretch transition-colors"
        style={{
          backgroundColor: "var(--bg-surface)",
          borderColor: isFestival ? currentEvent.colors.borderColor : "var(--border-default)",
        }}
      >
        {/* ── Cột trái (~53%): Brand Hero Banner ── */}
        <div className="hidden lg:block p-3.5">
          {isChristmas ? (
            <ChristmasLoginHero />
          ) : isNewYear ? (
            <NewYearLoginHero />
          ) : isFestival ? (
            <FestivalAuthHero />
          ) : (
            <LoginHero />
          )}
        </div>

        {/* ── Cột phải (~47%): Login Form ── */}
        {isChristmas ? (
          <ChristmasFormWrapper
            title="Đăng nhập tài khoản"
            badgeText="Giáng Sinh An Lành"
            linkPrompt="Chưa có tài khoản MeGo?"
            linkText="Đăng ký nhận ngay 500 điểm"
            linkTo={registerUrl}
          >
            <LoginForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleLoginSubmit}
              onSocialClick={handleSocialClick}
              registerLink={registerUrl}
              showRegisterLink={false}
            />
          </ChristmasFormWrapper>
        ) : isNewYear ? (
          <NewYearFormWrapper
            title="Đăng nhập tài khoản"
            badgeText="Chào Năm Mới Rực Rỡ"
            linkPrompt="Chưa có tài khoản MeGo?"
            linkText="Đăng ký nhận ngay 500 điểm"
            linkTo={registerUrl}
          >
            <LoginForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleLoginSubmit}
              onSocialClick={handleSocialClick}
              registerLink={registerUrl}
              showRegisterLink={false}
            />
          </NewYearFormWrapper>
        ) : isFestival ? (
          <FestivalAuthWrapper
            title="Đăng nhập tài khoản"
            linkPrompt="Chưa có tài khoản MeGo?"
            linkText="Đăng ký nhận ngay 500 điểm"
            linkTo={registerUrl}
          >
            <LoginForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleLoginSubmit}
              onSocialClick={handleSocialClick}
              registerLink={registerUrl}
              showRegisterLink={false}
            />
          </FestivalAuthWrapper>
        ) : (
          <div className="p-6 sm:p-10 lg:p-12 flex flex-col justify-center">
            <LoginForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleLoginSubmit}
              onSocialClick={handleSocialClick}
              registerLink={registerUrl}
            />
          </div>
        )}
      </div>
    </div>
  );
};

export default LoginPage;
