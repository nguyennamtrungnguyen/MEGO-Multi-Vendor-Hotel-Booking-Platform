import React, { useState, useEffect } from "react";
import { useSearchParams, useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { RegisterHero, RegisterForm, type RegisterFormValues } from "../components/register";
import {
  ChristmasFormWrapper,
  ChristmasLoginHero,
  NewYearFormWrapper,
  NewYearLoginHero,
  getSeasonalTheme,
} from "../components/login";
import { useAppSelector } from "../../../stores/store";
import { AuthService, getPostLoginPath } from "../../../services/auth.service";

export const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();

  const { isAuthenticated, user } = useAppSelector((state) => state.auth);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const seasonalTheme = getSeasonalTheme();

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
    document.title = "Đăng ký thành viên MeGo Club | Nhận ngay 500 điểm thưởng";
    window.scrollTo(0, 0);
  }, []);

  // Form submit handler — POST /api/auth/register → chuyển sang nhập OTP
  const handleRegisterSubmit = async (values: RegisterFormValues) => {
    setIsLoading(true);
    setErrorMessage(null);

    try {
      const res = await AuthService.register({
        email: values.email,
        password: values.password,
        fullName: values.fullName,
        phone: values.phoneNumber || undefined,
      });

      toast.success(res.message || "Đăng ký thành công! Vui lòng kiểm tra email.", {
        position: "top-right",
        autoClose: 5000,
      });

      const params = new URLSearchParams({ email: values.email });
      if (explicitRedirect) params.set("redirect", explicitRedirect);
      navigate(`/verify-email?${params.toString()}`, { replace: true });
    } catch (err) {
      setErrorMessage(
        err instanceof Error ? err.message : "Đăng ký thất bại. Vui lòng thử lại."
      );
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
      `Cổng đăng ký nhanh qua ${providerNames[provider]} chưa được hỗ trợ. Vui lòng hoàn tất biểu mẫu đăng ký tiêu chuẩn.`,
      { autoClose: 4000 }
    );
  };

  const loginUrl = `/login${
    searchParams.toString() ? `?${searchParams.toString()}` : ""
  }`;

  return (
    <div className="relative min-h-[calc(100vh-140px)] bg-gradient-to-br from-[#EEF2FF] via-[#F4F6FC] to-[#E0EAFF] py-6 sm:py-10 lg:py-12 px-4 sm:px-6 lg:px-8 flex items-center justify-center overflow-hidden">
      {/* Ambient Decorative Glow */}
      <div className="pointer-events-none absolute -top-24 -left-24 w-96 h-96 rounded-full bg-blue-400/15 blur-3xl" />
      <div className="pointer-events-none absolute -bottom-24 -right-24 w-96 h-96 rounded-full bg-indigo-400/15 blur-3xl" />

      <div className="relative z-10 w-full max-w-[1240px] bg-white/95 backdrop-blur-xl rounded-[32px] border border-white/80 shadow-[0_24px_60px_-15px_rgba(15,23,42,0.12)] overflow-hidden grid grid-cols-1 lg:grid-cols-[1.12fr_1fr] items-stretch">
        {/* ── Cột trái (~53%): Brand Hero Banner ── */}
        <div className="hidden lg:block p-3.5">
          {seasonalTheme === "christmas" ? (
            <ChristmasLoginHero
              title="Gia nhập MeGo Club"
              subtitle={
                <>
                  Mở khóa kỳ nghỉ đặc quyền cùng{" "}
                  <span className="font-bold" style={{ color: "#8F101C" }}>
                    MEGO
                  </span>
                  .
                </>
              }
              promoTitle="🌟 Quà tặng thành viên mới"
              promoDesc={
                <>
                  Đăng ký ngay & nhận <strong>500 MeGo Points</strong> cùng ưu đãi mùa lễ
                </>
              }
            />
          ) : seasonalTheme === "lunar-new-year" || seasonalTheme === "new-year" ? (
            <NewYearLoginHero
              year={new Date().getFullYear()}
              title="Gia nhập MeGo Club"
              subtitle="Năm mới rực rỡ, tích điểm thả ga cùng MEGO"
              promoTitle="Ưu đãi Thành Viên Mới"
              promoDesc={`Nhận 500 điểm thưởng & ưu đãi đến 50% đầu năm ${new Date().getFullYear()}`}
            />
          ) : (
            <RegisterHero />
          )}
        </div>

        {/* ── Cột phải (~47%): Register Form ── */}
        {seasonalTheme === "christmas" || seasonalTheme === "lunar-new-year" || seasonalTheme === "new-year" ? (
          seasonalTheme === "christmas" ? (
            <ChristmasFormWrapper
              title="Đăng ký tài khoản"
              subtitle={
                <>
                  Gia nhập{" "}
                  <span className="font-bold" style={{ color: "#E8C98A" }}>
                    MEGO Club
                  </span>{" "}
                  & nhận ngay 500 điểm thưởng.
                </>
              }
              linkPrompt="Đã có tài khoản MeGo?"
              linkText="Đăng nhập ngay"
              linkTo={loginUrl}
              registerLink={loginUrl}
            >
              <RegisterForm
                isLoading={isLoading}
                errorMessage={errorMessage}
                onSubmit={handleRegisterSubmit}
                onSocialClick={handleSocialClick}
                loginLink={loginUrl}
                showLoginLink={false}
                showHeader={false}
              />
            </ChristmasFormWrapper>
          ) : (
            <NewYearFormWrapper
              year={new Date().getFullYear()}
              title="Đăng ký tài khoản"
              subtitle={
                <>
                  Gia nhập{" "}
                  <span className="font-bold" style={{ color: "#E8C98A" }}>
                    MEGO Club
                  </span>{" "}
                  & nhận ngay 500 điểm thưởng.
                </>
              }
              linkPrompt="Đã có tài khoản MeGo?"
              linkText="Đăng nhập ngay"
              linkTo={loginUrl}
              registerLink={loginUrl}
            >
              <RegisterForm
                isLoading={isLoading}
                errorMessage={errorMessage}
                onSubmit={handleRegisterSubmit}
                onSocialClick={handleSocialClick}
                loginLink={loginUrl}
                showLoginLink={false}
                showHeader={false}
              />
            </NewYearFormWrapper>
          )
        ) : (
          <div className="p-6 sm:p-9 lg:p-11 flex flex-col justify-center">
            <RegisterForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleRegisterSubmit}
              onSocialClick={handleSocialClick}
              loginLink={loginUrl}
            />
          </div>
        )}
      </div>
    </div>
  );
};

export default RegisterPage;
