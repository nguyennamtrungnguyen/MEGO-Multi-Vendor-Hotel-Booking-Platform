import React from "react";
import { Link, Outlet } from "react-router-dom";
import { ArrowLeft } from "../common/Icons";

export const AuthLayout: React.FC = () => (
  <div className="relative min-h-screen">
    <Link
      to="/"
      className="fixed left-4 top-4 z-[60] inline-flex items-center gap-2 rounded-xl border border-white/80 bg-white/95 px-3 py-2 text-sm font-bold text-slate-700 shadow-lg backdrop-blur-sm transition-colors hover:border-red-200 hover:text-red-700"
    >
      <ArrowLeft className="h-4 w-4" />
      <span>Quay lại</span>
    </Link>
    <main className="min-h-screen">
      <Outlet />
    </main>
  </div>
);

export default AuthLayout;
