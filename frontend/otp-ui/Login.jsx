import { useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import {
  Button, Description, Form, InputOTP, Label, Link, Spinner, REGEXP_ONLY_DIGITS,
} from '@heroui/react';

function message(error, verifying) {
  switch (error.response?.status) {
    case 401: return 'Invalid code. Please try again.';
    case 410: return 'This code has expired. Request a new code.';
    case 429: return verifying ? 'Too many attempts. Try again in 15 minutes.' : 'Too many requests. Try again later.';
    default: return 'Could not reach the portal. Check your connection and try again.';
  }
}

function Login({ send, verify }) {
  const [identifier, setIdentifier] = useState('');
  const [sent, setSent] = useState(false);
  const [otp, setOtp] = useState('');
  const [error, setError] = useState('');
  const [pending, setPending] = useState('');
  const [retryAt, setRetryAt] = useState(0);
  const [seconds, setSeconds] = useState(0);
  const busy = useRef(false);
  const emailInput = useRef(null);
  const codeInput = useRef(null);
  const value = identifier.trim();
  const [local, domain] = value.split('@');

  useEffect(() => {
    if (!retryAt) return;
    const tick = () => {
      const left = Math.max(0, Math.ceil((retryAt - Date.now()) / 1000));
      setSeconds(left);
      if (!left) setRetryAt(0);
    };
    const timer = setInterval(tick, 1000);
    return () => clearInterval(timer);
  }, [retryAt]);

  async function request() {
    if (busy.current || (sent && seconds)) return;
    const valid = value.includes('@')
      ? /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)
      : /^[a-zA-Z0-9_-]{1,80}$/.test(value);
    if (!valid) {
      setError('Enter a valid email address or User ID.');
      emailInput.current?.focus();
      return;
    }
    busy.current = true;
    setError('');
    setPending('Sending...');
    try {
      await send(value);
      setSent(true);
      setOtp('');
      setSeconds(30);
      setRetryAt(Date.now() + 30000);
      codeInput.current?.focus();
    } catch (err) {
      setError(message(err, false));
    } finally {
      busy.current = false;
      setPending('');
    }
  }

  async function check(value) {
    if (busy.current || value.length !== 6 || !sent) return;
    busy.current = true;
    setPending('Verifying...');
    setError('');
    try {
      await verify(identifier.trim(), value);
    } catch (err) {
      setError(message(err, true));
      if ([401, 410, 429].includes(err.response?.status)) setOtp('');
      codeInput.current?.focus();
    } finally {
      busy.current = false;
      setPending('');
    }
  }

  function changeEmail() {
    if (busy.current) return;
    setSent(false);
    setOtp('');
    setError('');
  }

  const fieldId = sent ? 'login-otp' : 'login-username';
  return (
    <Form className="portal-form" noValidate onSubmit={e => {
      e.preventDefault();
      if (sent) check(otp);
      else request();
    }}>
      <div className="login-step" key={fieldId}>
        <Label htmlFor={fieldId}>{sent ? 'Verify your sign-in' : 'Email or User ID'}</Label>
        <Description id="login-hint">
          {sent
            ? 'We sent a 6-digit code to ' + (domain ? local[0] + '****@' + domain : 'your registered email') + '.'
            : 'Enter your email or User ID to receive a sign-in code.'}
        </Description>
        {sent ? (
          <InputOTP id={fieldId} ref={codeInput} maxLength={6} autoFocus variant="secondary"
            pattern={REGEXP_ONLY_DIGITS} inputMode="numeric" autoComplete="one-time-code"
            value={otp} onChange={value => { setOtp(value); setError(''); }}
            pasteTransformer={value => value.replace(/[\s-]/g, '')}
            onComplete={check} isInvalid={Boolean(error)} readOnly={Boolean(pending)}
            aria-invalid={Boolean(error)} aria-describedby={error ? "code-error" : "login-hint"} className="otp-slots">
            <InputOTP.Group>
              <InputOTP.Slot index={0} /><InputOTP.Slot index={1} /><InputOTP.Slot index={2} />
            </InputOTP.Group>
            <InputOTP.Separator />
            <InputOTP.Group>
              <InputOTP.Slot index={3} /><InputOTP.Slot index={4} /><InputOTP.Slot index={5} />
            </InputOTP.Group>
          </InputOTP>
        ) : (
          <input ref={emailInput} id={fieldId} type="text" required maxLength={150}
            autoFocus autoComplete="username" autoCapitalize="none" spellCheck={false}
            placeholder="e.g. arunkumar_2027" readOnly={Boolean(pending)}
            aria-invalid={Boolean(error)} aria-describedby={error ? 'login-error' : 'login-hint'}
            value={identifier} onChange={e => { setIdentifier(e.target.value); setError(''); }} />
        )}
        <span className="field-error" data-visible={!!error} id={sent ? 'code-error' : 'login-error'}
          role={error ? 'alert' : undefined}>{error}</span>
      </div>
      <Button type="submit" className="otp-primary" isPending={Boolean(pending)}
        isDisabled={sent && otp.length !== 6}>
        {pending && <Spinner color="current" size="sm" />}
        {pending || (sent ? 'Verify' : 'Send OTP')}
      </Button>
      {sent && <div className="otp-options">
        <span>Didn't receive a code? <Link
          isDisabled={Boolean(pending || seconds)} onPress={request}>
          {seconds ? 'Resend in ' + seconds + 's' : 'Resend'}
        </Link></span>
        <Link isDisabled={Boolean(pending)} onPress={changeEmail}>Change email</Link>
      </div>}
    </Form>
  );
}

export function mountLogin(container, props) {
  const root = createRoot(container);
  root.render(<Login {...props} />);
  return () => root.unmount();
}
