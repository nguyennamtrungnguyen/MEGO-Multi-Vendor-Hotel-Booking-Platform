import React from "react";
import PolicyLayout from "../PolicyLayout";
import { POLICIES } from "../policyContent";

export const BookingTermsPage: React.FC = () => {
  const policy = POLICIES["booking-terms"];
  return <PolicyLayout policy={policy} />;
};

export default BookingTermsPage;
