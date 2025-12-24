import { Container, Paper, Title, TextInput, PasswordInput, Button, Anchor, Text } from '@mantine/core';
import { useForm } from '@mantine/form';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export function Login() {
  const navigate = useNavigate();
  const login = useAuthStore((state) => state.login);
  
  const form = useForm({
    initialValues: {
      username: '',
      password: '',
    },
  });

  const handleSubmit = async (values: typeof form.values) => {
    try {
      const response = await axios.post('/api/auth/login', values);
      if (response.data.code === 0) {
        login(response.data.data);
        navigate('/chat');
      } else {
        alert(response.data.message);
      }
    } catch (error: any) {
      if (error.message === "Unauthorized") {
          alert("Invalid credentials or login failed.");
      } else {
          alert(error.message);
      }
    }
  };

  return (
    <Container size={420} my={40}>
      <Title ta="center">Welcome back!</Title>
      <Paper withBorder shadow="md" p={30} mt={30} radius="md">
        <form onSubmit={form.onSubmit(handleSubmit)}>
          <TextInput label="Username" placeholder="Your username" required {...form.getInputProps('username')} />
          <PasswordInput label="Password" placeholder="Your password" required mt="md" {...form.getInputProps('password')} />
          <Button fullWidth mt="xl" type="submit">
            Login
          </Button>
        </form>
        <Text c="dimmed" size="sm" ta="center" mt={5}>
          Don't have an account?{' '}
          <Anchor size="sm" component="button" onClick={() => navigate('/register')}>
            Register
          </Anchor>
        </Text>
      </Paper>
    </Container>
  );
}
