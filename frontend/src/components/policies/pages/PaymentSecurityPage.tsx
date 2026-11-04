import React from "react";
import PolicyLayout from "../PolicyLayout";
import { POLICIES } from "../policyContent";

export const PaymentSecurityPage: React.FC = () => {
  const policy = POLICIES["payment-security"];
  return <PolicyLayout policy={policy} />;
};

export default PaymentSecurityPage;
